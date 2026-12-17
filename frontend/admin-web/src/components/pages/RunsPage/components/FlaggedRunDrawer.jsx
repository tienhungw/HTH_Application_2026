import { useState } from 'react';
import { useApi } from '../../../../hooks/useApi';
import { runService } from '../../../../service/runService';
import { dateTime, dec, duration, km, num } from '../../../../utils/format';
import { label } from '../../../config/labels';
import { TrackPreview } from '../../../charts/TrackPreview';
import { ActionDialog } from '../../../common/ActionDialog';
import { Drawer } from '../../../common/Drawer';
import { Icon } from '../../../common/Icon';
import { ErrorBanner, Loading } from '../../../common/Feedback';
import { KeyValue } from '../../../common/KeyValue';
import { StatusBadge } from '../../../common/StatusBadge';

const VERDICTS = {
  CLEARED: {
    title: 'Kết luận: buổi chạy hợp lệ',
    message: 'Bỏ cờ ở mọi nơi: buổi chạy được tính lại vào thành tích, bảng xếp hạng CLB và tổng quãng đường. Người chạy nhận thông báo kết quả.',
    confirm: 'Bỏ cờ – hợp lệ',
    success: 'Đã bỏ cờ buổi chạy',
  },
  CONFIRMED_CHEAT: {
    title: 'Kết luận: xác nhận gian lận',
    message: 'Buổi chạy bị loại khỏi mọi bảng xếp hạng CLB, trừ khỏi tổng quãng đường và không tính vào thống kê cá nhân. Người chạy nhận thông báo kết quả.',
    confirm: 'Xác nhận gian lận',
    success: 'Đã xác nhận gian lận',
  },
};

/**
 * Chi tiết buổi bị gắn cờ: đường chạy so với tuyến, số liệu, từng đoạn bị gắn cờ, bất thường từ thiết bị,
 * và kết luận của admin (hợp lệ / gian lận). onChanged: tải lại danh sách sau khi kết luận.
 */
export function FlaggedRunDrawer({ runId, onClose, onChanged }) {
  const { data: d, error, loading, reload } = useApi(() => runService.detail(runId), [runId]);
  const [verdict, setVerdict] = useState(null);
  const canReview = d && d.status === 'FINISHED';
  return (
    <Drawer title="Chi tiết buổi chạy bị gắn cờ" onClose={onClose}>
      <ErrorBanner error={error} what="Chi tiết buổi chạy" />
      {loading && !d ? <Loading text="Đang tải buổi chạy…" /> : null}
      {d ? (
        <>
          <div className="action-panel">
            <div className="actions">
              <span>Kết luận hiện tại:</span>
              <StatusBadge group="integrityStatus" value={d.integrityStatus} />
              <div style={{ flex: 1 }} />
              {canReview && d.integrityStatus !== 'CLEARED' ? (
                <button type="button" className="btn" onClick={() => setVerdict('CLEARED')}><Icon name="check" /> Hợp lệ – bỏ cờ</button>
              ) : null}
              {canReview && d.integrityStatus !== 'CONFIRMED_CHEAT' ? (
                <button type="button" className="btn danger-outline" onClick={() => setVerdict('CONFIRMED_CHEAT')}><Icon name="ban" /> Xác nhận gian lận</button>
              ) : null}
            </div>
            <div className="hint">
              {canReview
                ? 'Xem đường chạy so với tuyến gợi ý và các đoạn bị gắn cờ bên dưới trước khi kết luận. Có thể đổi kết luận sau.'
                : 'Chỉ kết luận được buổi chạy đã kết thúc.'}
            </div>
          </div>
          <TrackPreview route={d.routeGeometry?.coordinates} track={d.trackGeometry?.coordinates} />
          <KeyValue items={[
            ['Kết luận', <StatusBadge group="integrityStatus" value={d.integrityStatus} />],
            ['Lý do', <div className="chips">{(d.integrityReasons ?? []).map((k) => <span key={k} className="chip">{label('integrityReason', k)}</span>)}</div>],
            ['Trạng thái buổi', <StatusBadge group="runStatus" value={d.status} />],
            ['Tính thành tích', d.counted ? 'Có' : 'Không'],
            ['Thời gian', `${dateTime(d.startedAt)} → ${dateTime(d.finishedAt)}`],
            ['Quãng đường', km(d.distanceMeters, 2)],
            ['Thời gian chạy', duration(d.activeDurationSeconds)],
            ['Tốc độ trung bình', d.averageSpeedKmh ? `${dec(d.averageSpeedKmh, 1)} km/h` : '—'],
            ['Nhịp tim trung bình', d.averageHeartRate ? `${num(d.averageHeartRate)} bpm` : '—'],
            ['Quãng đường nghi ngờ', `${km(d.suspectedDistanceMeters, 2)} (${dec((d.suspectedRatio ?? 0) * 100, 1)}%)`],
            d.reviewedAt ? ['Người xem xét', `${d.reviewedBy ?? '—'} lúc ${dateTime(d.reviewedAt)}`] : null,
            d.reviewNote ? ['Ghi chú', d.reviewNote] : null,
            ['Người chạy', <span className="mono">{d.userId}</span>],
            ['Thiết bị', <span className="mono">{d.deviceId ?? '—'}</span>],
          ]} />
          <h4 className="section-title">Các đoạn bị gắn cờ</h4>
          {d.flags?.length ? (
            <div className="table-wrap">
              <table>
                <thead><tr><th>Lý do</th><th>Thời điểm</th><th className="n">Tốc độ tối đa</th><th className="n">Quãng đường</th></tr></thead>
                <tbody>
                  {d.flags.map((f, i) => (
                    <tr key={`${f.reason}-${i}`}>
                      <td>{label('integrityReason', f.reason)}</td>
                      <td>{dateTime(f.startedAt)}</td>
                      <td className="n">{f.maxSpeedKmh ? `${num(Math.round(f.maxSpeedKmh))} km/h` : '—'}</td>
                      <td className="n">{km(f.distanceMeters, 2)}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          ) : <div className="muted">Không có đoạn chi tiết.</div>}
          {d.deviceAnomalies?.length ? (
            <>
              <h4 className="section-title">Bất thường từ thiết bị</h4>
              <div className="alerts">
                {d.deviceAnomalies.map((a, i) => (
                  <div key={i} className="service">
                    <span>{a.detail}</span>
                    <StatusBadge tone="serious" text={dateTime(a.detectedAt)} />
                  </div>
                ))}
              </div>
            </>
          ) : null}
        </>
      ) : null}
      {verdict ? (
        <ActionDialog
          title={VERDICTS[verdict].title}
          message={VERDICTS[verdict].message}
          confirmText={VERDICTS[verdict].confirm}
          danger={verdict === 'CONFIRMED_CHEAT'}
          reason={{ required: false, label: 'Ghi chú cho người chạy', min: 1, hint: 'Không bắt buộc, tối đa 500 ký tự.', field: 'note' }}
          successText={VERDICTS[verdict].success}
          onConfirm={(note) => runService.review(runId, verdict, note)}
          onDone={() => {
            reload();
            onChanged?.();
          }}
          onClose={() => setVerdict(null)}
        />
      ) : null}
    </Drawer>
  );
}
