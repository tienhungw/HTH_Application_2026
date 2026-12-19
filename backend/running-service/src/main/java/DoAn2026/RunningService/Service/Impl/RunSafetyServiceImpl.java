package DoAn2026.RunningService.Service.Impl;

import DoAn2026.Common.Utils.TimeUtils;

import DoAn2026.Common.Constants.KafkaTopics;
import DoAn2026.Common.Constants.RedisKeys;
import DoAn2026.Common.Event.EventPublisher;
import DoAn2026.Common.Event.Payload.RunningPayloads.HealthAlertRaisedPayload;
import DoAn2026.Common.Event.Payload.RunningPayloads.SosTriggeredPayload;
import DoAn2026.Common.Exception.AppException;
import DoAn2026.Common.Utils.Ids;
import DoAn2026.Common.Utils.TransactionUtils;
import DoAn2026.RunningService.Configuration.RunningServiceProperties.HeartRateProperties;
import DoAn2026.RunningService.Configuration.RunningServiceProperties.RunningProperties;
import DoAn2026.RunningService.Dto.Request.SosRequest;
import DoAn2026.RunningService.Dto.Response.HeartRateAlertResponse;
import DoAn2026.RunningService.Dto.Response.SosResponse;
import DoAn2026.RunningService.Entity.Run;
import DoAn2026.RunningService.Entity.RunHeartRateAlert;
import DoAn2026.RunningService.Entity.SosRecord;
import DoAn2026.RunningService.Enums.AlertOutcome;
import DoAn2026.RunningService.Enums.AlertPhase;
import DoAn2026.RunningService.Enums.LocationSource;
import DoAn2026.RunningService.Enums.RunEventType;
import DoAn2026.RunningService.Enums.SosSource;
import DoAn2026.RunningService.Exception.RunningErrorCode;
import DoAn2026.RunningService.Repository.HeartRateAlertRepository;
import DoAn2026.RunningService.Repository.RunRepository;
import DoAn2026.RunningService.Repository.SosRecordRepository;
import DoAn2026.RunningService.Service.HeartRateState;
import DoAn2026.RunningService.Service.HeartRateStateStore;
import DoAn2026.RunningService.Service.RunRealtimePublisher;
import DoAn2026.RunningService.Service.RunSafetyService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.MessageSource;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Mọi thay đổi trạng thái chạy trong transaction có khóa dòng buổi chạy (cùng khóa với luồng cảm biến, API
 * "Tắt" và job hạn), nên ba nguồn không bao giờ chồng lên nhau. Đóng cảnh báo bằng UPDATE có điều kiện
 * (outcome IS NULL): phòng hờ thêm khi hai bên cùng xử lý một cảnh báo.
 *
 * <p>Trạng thái Redis (running:hr:{runId}) ghi NGAY trong transaction, khi còn giữ khóa
 * ({@link HeartRateStateStore#saveInTransaction}); rollback thì xóa key. Trước đây ghi sau commit (khóa đã nhả) nên một
 * mẫu nhịp tim chen vào có thể ghi đè ALERTING cũ lên COOLDOWN / MUTED / SOS_SENT: cảnh báo kẹt, không có SOS tự động.
 * Sorted set hạn (addDeadline / removeDeadline) và xóa key khi kết thúc vẫn sau commit: chỉ đặt hạn khi cảnh báo đã thật
 * sự lưu; ZREM lặp lại vô hại.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RunSafetyServiceImpl implements RunSafetyService {

    static final String ALERT_TYPE_HIGH = "HIGH_HEART_RATE";
    private static final int MAX_ATTEMPT = 20;
    private static final Locale SOS_NOTE_LOCALE = Locale.forLanguageTag("vi");
    private static final String MAPS_URL = "https://maps.google.com/?q=%s,%s";

    private final RunRepository runRepository;
    private final HeartRateAlertRepository alertRepository;
    private final HeartRateStateStore stateStore;
    private final RunRealtimePublisher realtime;
    private final EventPublisher eventPublisher;
    private final RunningProperties properties;
    private final MessageSource messageSource;
    private final NewTransactionRunner newTransaction;
    private final Clock clock;
    private final SosRecordRepository sosRepository;
    private final StringRedisTemplate redis;

    @Override
    public void onSample(String runId, int bpm, LocalDateTime recordedAt) {
        // Gọi từ callback sau commit của bản tin: phải là transaction mới (xem NewTransactionRunner)
        newTransaction.run(() -> runRepository.lockById(runId)
                .filter(run -> run.getStatus().isActive())
                .ifPresent(run -> evaluate(run, bpm, recordedAt)));
    }

    private void evaluate(Run run, int bpm, LocalDateTime recordedAt) {
        HeartRateProperties hr = properties.getHeartRate();
        HeartRateState state = stateStore.load(run.getId());
        LocalDateTime now = TimeUtils.now(clock);
        // 0. Lưới an toàn: ALERTING đã quá hạn khá lâu mà job chưa xử lý → đối chiếu database
        if (state.getPhase() == AlertPhase.ALERTING && overdue(state, now, hr)) {
            state = recoverOverdueAlert(run, state);
        }
        // 1. Hết tạm ngừng / theo dõi thêm: phải vượt ngưỡng lại đủ sustain mới cảnh báo
        if ((state.getPhase() == AlertPhase.MUTED || state.getPhase() == AlertPhase.COOLDOWN)
                && (state.getUntil() == null || TimeUtils.toEpochMilli(now) >= state.getUntil())) {
            state.setPhase(AlertPhase.MONITORING);
            state.setUntil(null);
            state.setOverSince(null);
        }
        long t = TimeUtils.toEpochMilli(recordedAt);
        if (state.getPhase() == AlertPhase.MONITORING) {
            if (bpm >= run.getHrAlertThreshold()) {
                boolean gap = state.getLastSampleAt() != null && t - state.getLastSampleAt() > hr.getSampleGapReset().toMillis();
                if (state.getOverSince() == null || gap) {
                    // Mất mẫu quá lâu thì không biết khoảng giữa có còn vượt ngưỡng không: đếm lại từ đầu
                    state.setOverSince(t);
                }
                if (t - state.getOverSince() >= hr.getSustain().toMillis()) {
                    openAlert(run, state, bpm, now);
                }
            } else {
                state.setOverSince(null);
            }
        }
        // Thời gian theo đồng hồ thiết bị (Device đã kiểm tra lệch giờ), không theo giờ nhận
        state.setLastSampleAt(t);
        stateStore.saveInTransaction(state);
    }

    // Quá deadline + ack-grace + stale-alert-margin (job hạn chạy mỗi deadline-sweep-interval nên lẽ ra đã xử lý)
    private static boolean overdue(HeartRateState state, LocalDateTime now, HeartRateProperties hr) {
        if (state.getAlertId() == null || state.getDeadline() == null) {
            return true;
        }
        long limit = state.getDeadline() + hr.getAckGrace().toMillis() + hr.getStaleAlertMargin().toMillis();
        return TimeUtils.toEpochMilli(now) > limit;
    }

    /**
     * Cảnh báo trong Redis còn mở trong database: chỉ là hạn bị mất khỏi sorted set → đưa lại cho job. Đã đóng (hoặc
     * không có): Redis lệch database (ví dụ buổi chạy kẹt từ trước bản sửa) → dựng lại từ database rồi đánh giá tiếp mẫu
     * hiện tại theo trạng thái mới. Truy vấn chỉ chạy trong trường hợp bất thường này, không chạy mỗi mẫu.
     */
    private HeartRateState recoverOverdueAlert(Run run, HeartRateState state) {
        String runId = run.getId();
        Optional<RunHeartRateAlert> open = state.getAlertId() == null ? Optional.empty()
                : alertRepository.findByIdAndRunIdAndOutcomeIsNull(state.getAlertId(), runId);
        if (open.isPresent()) {
            long deadline = TimeUtils.toEpochMilli(open.get().getDeadlineAt());
            TransactionUtils.runAfterCommit(() -> stateStore.addDeadline(runId, deadline));
            return state;
        }
        log.warn("Heart-rate state of run {} stuck in ALERTING for closed alert {}: rebuilding from database",
                runId, state.getAlertId());
        HeartRateState rebuilt = stateStore.rebuild(runId);
        rebuilt.setLastSampleAt(state.getLastSampleAt());
        return rebuilt;
    }

    private void openAlert(Run run, HeartRateState state, int bpm, LocalDateTime now) {
        HeartRateProperties hr = properties.getHeartRate();
        int attempt = Math.min(MAX_ATTEMPT, state.getMisses() + 1);
        LocalDateTime deadline = now.plus(hr.getAlertWindow());
        // saveAndFlush: unique index ux_hr_alerts_open chặn ngay nếu đã có cảnh báo đang mở
        RunHeartRateAlert alert = alertRepository.saveAndFlush(RunHeartRateAlert.builder()
                .id(Ids.newId())
                .runId(run.getId())
                .userId(run.getUserId())
                .attempt((short) attempt)
                .heartRate((short) bpm)
                .threshold(run.getHrAlertThreshold())
                .latitude(run.getLastLat())
                .longitude(run.getLastLng())
                .startedAt(now)
                .deadlineAt(deadline)
                .build());
        state.setPhase(AlertPhase.ALERTING);
        state.setAlertId(alert.getId());
        state.setDeadline(TimeUtils.toEpochMilli(deadline));
        state.setOverSince(null);
        String runId = run.getId();
        TransactionUtils.runAfterCommit(() -> stateStore.addDeadline(runId, TimeUtils.toEpochMilli(deadline)));

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("alertId", alert.getId());
        data.put("heartRate", bpm);
        data.put("threshold", (int) run.getHrAlertThreshold());
        data.put("attempt", attempt);
        data.put("maxAttempts", hr.getMaxConsecutiveMisses());
        data.put("vibrateSeconds", hr.getAlertWindow().toSeconds());
        data.put("deadline", deadline);
        realtime.eventAfterCommit(run.getUserId(), RunEventType.HEART_RATE_ALERT_STARTED, runId, run.getStatus(), data);
        // Push qua Social: app chạy nền thì WebSocket đã đóng, vẫn phải báo được
        eventPublisher.publishAfterCommit(KafkaTopics.HEALTH_ALERT_RAISED, run.getUserId(),
                HealthAlertRaisedPayload.builder()
                        .alertId(alert.getId())
                        .userId(run.getUserId())
                        .runId(runId)
                        .alertType(ALERT_TYPE_HIGH)
                        .heartRate(bpm)
                        .threshold((int) run.getHrAlertThreshold())
                        .latitude(run.getLastLat())
                        .longitude(run.getLastLng())
                        .raisedAt(now)
                        .build());
        log.warn("Heart-rate alert {} (attempt {}) for run {}: {} bpm >= {}", alert.getId(), attempt, runId, bpm,
                run.getHrAlertThreshold());
    }

    @Override
    @Transactional
    public HeartRateAlertResponse acknowledge(String userId, String alertId) {
        Run run = runRepository.lockActive(userId).orElseThrow(() -> new AppException(RunningErrorCode.ALERT_NOT_ACTIVE));
        RunHeartRateAlert alert = alertRepository.findByIdAndRunIdAndOutcomeIsNull(alertId, run.getId())
                .orElseThrow(() -> new AppException(RunningErrorCode.ALERT_NOT_ACTIVE));
        HeartRateProperties hr = properties.getHeartRate();
        LocalDateTime now = TimeUtils.now(clock);
        // Bấm trễ do mạng vẫn nhận trong ack-grace; quá nữa thì job đã (hoặc sắp) tính là bỏ lỡ
        if (now.isAfter(alert.getDeadlineAt().plus(hr.getAckGrace()))
                || alertRepository.close(alertId, AlertOutcome.ACKNOWLEDGED, now) == 0) {
            throw new AppException(RunningErrorCode.ALERT_NOT_ACTIVE);
        }
        HeartRateState state = stateStore.load(run.getId());
        LocalDateTime mutedUntil = now.plus(hr.getMuteAfterAck());
        state.setPhase(AlertPhase.MUTED);
        state.setUntil(TimeUtils.toEpochMilli(mutedUntil));
        state.setMisses(0);
        state.setOverSince(null);
        state.clearAlert();
        String runId = run.getId();
        stateStore.saveInTransaction(state);
        TransactionUtils.runAfterCommit(() -> stateStore.removeDeadline(runId));
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("alertId", alertId);
        data.put("outcome", AlertOutcome.ACKNOWLEDGED);
        data.put("mutedUntil", mutedUntil);
        data.put("misses", 0);
        realtime.eventAfterCommit(userId, RunEventType.HEART_RATE_ALERT_ENDED, runId, run.getStatus(), data);
        log.info("Heart-rate alert {} acknowledged, muted until {}", alertId, mutedUntil);
        return HeartRateAlertResponse.builder().alertId(alertId).outcome(AlertOutcome.ACKNOWLEDGED)
                .mutedUntil(mutedUntil).build();
    }

    @Override
    public void handleExpired(String runId) {
        newTransaction.run(() -> runRepository.lockById(runId)
                .filter(run -> run.getStatus().isActive())
                .ifPresent(this::expire));
    }

    private void expire(Run run) {
        HeartRateProperties hr = properties.getHeartRate();
        RunHeartRateAlert alert = alertRepository.findFirstByRunIdAndOutcomeIsNull(run.getId()).orElse(null);
        LocalDateTime now = TimeUtils.now(clock);
        if (alert == null) {
            return;
        }
        if (now.isBefore(alert.getDeadlineAt().plus(hr.getAckGrace()))) {
            // Chưa tới hạn (job lấy sớm do lệch đồng hồ giữa các tiến trình): đặt lại hạn
            TransactionUtils.runAfterCommit(() -> stateStore.addDeadline(run.getId(), TimeUtils.toEpochMilli(alert.getDeadlineAt())));
            return;
        }
        if (alertRepository.close(alert.getId(), AlertOutcome.MISSED, now) == 0) {
            return;
        }
        HeartRateState state = stateStore.load(run.getId());
        // attempt = số lần bỏ lỡ trước đó + 1: dùng bản ghi trong database, không phụ thuộc Redis
        int misses = alert.getAttempt();
        state.setMisses(misses);
        state.clearAlert();
        state.setOverSince(null);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("alertId", alert.getId());
        data.put("outcome", AlertOutcome.MISSED);
        data.put("misses", misses);
        data.put("maxAttempts", hr.getMaxConsecutiveMisses());
        if (misses >= hr.getMaxConsecutiveMisses()) {
            String note = messageSource.getMessage("running.sos.auto_heart_rate_note",
                    new Object[]{hr.getMaxConsecutiveMisses()}, SOS_NOTE_LOCALE);
            SosResponse sos = triggerAutomaticSos(run, note);
            state.setPhase(AlertPhase.SOS_SENT);
            state.setUntil(null);
            realtime.eventAfterCommit(run.getUserId(), RunEventType.HEART_RATE_ALERT_ENDED, run.getId(), run.getStatus(), data);
            Map<String, Object> sosData = new LinkedHashMap<>();
            sosData.put("sosId", sos.getSosId());
            sosData.put("source", "AUTO_HEART_RATE");
            sosData.put("locationSource", sos.getLocationSource());
            sosData.put("mapsUrl", sos.getMapsUrl());
            realtime.eventAfterCommit(run.getUserId(), RunEventType.SOS_SENT, run.getId(), run.getStatus(), sosData);
            log.warn("Run {}: {} heart-rate alerts missed in a row, automatic SOS {}", run.getId(), misses, sos.getSosId());
        } else {
            LocalDateTime until = now.plus(hr.getCooldownAfterMiss());
            state.setPhase(AlertPhase.COOLDOWN);
            state.setUntil(TimeUtils.toEpochMilli(until));
            data.put("cooldownUntil", until);
            realtime.eventAfterCommit(run.getUserId(), RunEventType.HEART_RATE_ALERT_ENDED, run.getId(), run.getStatus(), data);
            log.info("Heart-rate alert {} missed ({} in a row), cooldown until {}", alert.getId(), misses, until);
        }
        stateStore.saveInTransaction(state);
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void onRunEnded(String runId, LocalDateTime now) {
        alertRepository.closeOpenOfRun(runId, AlertOutcome.RUN_ENDED, now);
        TransactionUtils.runAfterCommit(() -> stateStore.clear(runId));
    }

    @Override
    public HeartRateState currentState(String runId) {
        return stateStore.peek(runId);
    }

    // ---------- SOS (bấm tay hoặc tự động khi bỏ qua cảnh báo nhịp tim) ----------

    @Override
    @Transactional
    public SosResponse triggerSos(String userId, SosRequest request) {
        String note = request.getNote() == null || request.getNote().isBlank() ? null : request.getNote().trim();
        return send(userId, runRepository.findActive(userId).orElse(null), SosSource.MANUAL,
                request.getLatitude(), request.getLongitude(), note);
    }

    // SOS tự động khi bỏ lỡ cảnh báo nhịp tim liên tiếp. Chỉ gọi từ luồng hết hạn cảnh báo, trong transaction đã khóa
    // dòng buổi chạy (trước khi gộp: Propagation.MANDATORY trên SosService.triggerAutomatic)
    private SosResponse triggerAutomaticSos(Run run, String note) {
        return send(run.getUserId(), run, SosSource.AUTO_HEART_RATE, null, null, note);
    }

    private SosResponse send(String userId, Run activeRun, SosSource source, Double phoneLat, Double phoneLng, String note) {
        String sosId = Ids.newId();
        String existing = acquireLock(userId, sosId);
        if (existing != null) {
            // Người hoảng sợ thường bấm nhiều lần: trả SOS vừa gửi, không nhắn SMS lần nữa
            log.info("Duplicate SOS of user {} within {}: reusing {}", userId,
                    properties.getSos().getDuplicateWindow(), existing);
            return sosRepository.findById(existing).map(r -> toResponse(r, true))
                    .orElseGet(() -> SosResponse.builder().sosId(existing).duplicate(true)
                            .locationSource(LocationSource.NONE).build());
        }
        LocalDateTime now = TimeUtils.now(clock);
        Double lat = null;
        Double lng = null;
        LocationSource locationSource = LocationSource.NONE;
        if (activeRun != null && activeRun.getLastLat() != null && activeRun.getLastPointAt() != null
                && !activeRun.getLastPointAt().isBefore(now.minus(properties.getSos().getDeviceLocationMaxAge()))) {
            lat = activeRun.getLastLat();
            lng = activeRun.getLastLng();
            locationSource = LocationSource.DEVICE;
        } else if (phoneLat != null && phoneLng != null) {
            lat = phoneLat;
            lng = phoneLng;
            locationSource = LocationSource.PHONE;
        }
        SosRecord record = sosRepository.save(SosRecord.builder()
                .id(sosId)
                .userId(userId)
                .runId(activeRun == null ? null : activeRun.getId())
                .source(source)
                .latitude(lat)
                .longitude(lng)
                .locationSource(locationSource)
                .note(note)
                .createdAt(now)
                .build());
        eventPublisher.publishAfterCommit(KafkaTopics.SOS_TRIGGERED, userId, SosTriggeredPayload.builder()
                .sosId(sosId)
                .userId(userId)
                .runId(record.getRunId())
                .latitude(lat)
                .longitude(lng)
                .note(note)
                .triggeredAt(now)
                .build());
        log.warn("SOS {} ({}) sent by user {}, location {}", sosId, source, userId, locationSource);
        return toResponse(record, false);
    }

    /**
     * SET running:sos-lock:{userId} sosId NX PX duplicate-window. Trả sosId cũ nếu vừa gửi; null nếu được gửi mới.
     * Transaction rollback thì xóa khóa, để lần bấm sau vẫn gửi được.
     */
    private String acquireLock(String userId, String sosId) {
        String key = RedisKeys.runningSosLock(userId);
        try {
            Boolean acquired = redis.opsForValue().setIfAbsent(key, sosId, properties.getSos().getDuplicateWindow());
            if (!Boolean.TRUE.equals(acquired)) {
                String current = redis.opsForValue().get(key);
                if (current != null) {
                    return Ids.normalize(current);
                }
            }
        } catch (Exception e) {
            // SOS quan trọng hơn chống trùng: Redis lỗi vẫn gửi
            log.warn("SOS lock unavailable for user {}: {}", userId, e.getMessage());
            return null;
        }
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCompletion(int status) {
                    if (status != STATUS_COMMITTED) {
                        try {
                            redis.delete(key);
                        } catch (Exception ignored) {
                            // Khóa sẽ hết hạn sau duplicate-window
                        }
                    }
                }
            });
        }
        return null;
    }

    static SosResponse toResponse(SosRecord record, boolean duplicate) {
        boolean hasLocation = record.getLatitude() != null && record.getLongitude() != null;
        return SosResponse.builder()
                .sosId(record.getId())
                .duplicate(duplicate)
                .locationSource(record.getLocationSource())
                .latitude(record.getLatitude())
                .longitude(record.getLongitude())
                .mapsUrl(hasLocation ? String.format(Locale.ROOT, MAPS_URL, record.getLatitude(), record.getLongitude()) : null)
                .build();
    }
}
