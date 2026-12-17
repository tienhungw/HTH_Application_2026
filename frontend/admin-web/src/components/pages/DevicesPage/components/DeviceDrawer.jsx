import { useState } from 'react';
import { useApi } from '../../../../hooks/useApi';
import { deviceService } from '../../../../service/deviceService';
import { ago, date, dateTime, dec, num } from '../../../../utils/format';
import { LABELS, enumOptions, label } from '../../../config/labels';
import { Meter } from '../../../charts/Meter';
import { ActionDialog } from '../../../common/ActionDialog';
import { Drawer } from '../../../common/Drawer';
import { ErrorBanner, Loading } from '../../../common/Feedback';
import { Icon } from '../../../common/Icon';
import { KeyValue } from '../../../common/KeyValue';
import { Pager } from '../../../common/Pager';
import { Person } from '../../../common/Person';
import { Select } from '../../../common/Select';
import { StatusBadge } from '../../../common/StatusBadge';
import { Table } from '../../../common/Table';

/**
 * Chi tiết thiết bị: dữ liệu cảm biến gần nhất, các tài khoản đang ghép (gỡ từng người hoặc tất cả), phiên đang dùng,
 * lịch sử qua mọi chủ sở hữu; vô hiệu hóa / bật lại, cấp lại mật khẩu MQTT.
 * onCredentials: mở hộp thoại hiện mật khẩu mới (chỉ một lần).
 */
export function DeviceDrawer({ device, onClose, onChanged, onCredentials }) {
  const id = device.deviceId;
  const detail = useApi(() => deviceService.detail(id), [id]);
  const [eventType, setEventType] = useState('');
  const [historyPage, setHistoryPage] = useState(0);
  const history = useApi(() => deviceService.history(id, { eventType, page: historyPage, size: 8 }), [id, eventType, historyPage]);
  const [dialog, setDialog] = useState(null);
  const d = detail.data ?? device;
  const t = d.latestTelemetry;
  const pairings = d.pairings ?? [];
  const disabled = d.lifecycleStatus === 'DISABLED';
  const afterChange = () => {
    detail.reload();
    history.reload();
    onChanged();
  };

  const historyColumns = [
    { key: 'at', title: 'Thời điểm', render: (h) => <span title={dateTime(h.createdAt)}>{ago(h.createdAt)}</span> },
    { key: 'type', title: 'Sự kiện', render: (h) => <StatusBadge tone={toneFor(h.eventType)} text={label('deviceEvent', h.eventType)} /> },
    { key: 'reason', title: 'Nguyên nhân', render: (h) => (h.reason ? label('deviceReason', h.reason) : '—') },
    { key: 'note', title: 'Ghi chú', render: (h) => h.note || '—' },
  ];

  return (
    <Drawer title={d.name || d.deviceCode} onClose={onClose}>
      <div className="action-panel">
        <div className="actions">
          <StatusBadge group="lifecycle" value={d.lifecycleStatus} />
          <StatusBadge group="connection" value={d.connectionStatus} />
          <div style={{ flex: 1 }} />
          {disabled ? (
            <button type="button" className="btn primary" onClick={() => setDialog('ENABLE')}><Icon name="unlock" /> Bật lại</button>
          ) : (
            <button type="button" className="btn danger-outline" onClick={() => setDialog('DISABLE')}><Icon name="ban" /> Vô hiệu hóa</button>
          )}
          <button type="button" className="btn" onClick={() => setDialog('RESET')}><Icon name="key" /> Cấp lại mật khẩu MQTT</button>
          {pairings.length > 0 ? (
            <button type="button" className="btn" onClick={() => setDialog({ unpair: null })}><Icon name="link" /> Gỡ mọi tài khoản</button>
          ) : null}
        </div>
        <div className="hint">
          {disabled
            ? 'Thiết bị đang bị vô hiệu hóa: broker từ chối kết nối, không ai ghép được.'
            : 'Vô hiệu hóa: ngắt kết nối ngay và gỡ mọi tài khoản đang ghép. Dùng khi thiết bị bị mất hoặc bị nhận trộm.'}
        </div>
      </div>
      {detail.loading && !detail.data ? <Loading text="Đang tải thiết bị…" /> : null}
      <ErrorBanner error={detail.error} what="Chi tiết thiết bị" />

      <KeyValue items={[
        ['Mã thiết bị', <span className="mono">{d.deviceCode}</span>],
        ['Model', d.model || '—'],
        detail.data ? ['Firmware', d.firmwareVersion || '—'] : null,
        ['Gửi dữ liệu lần cuối', d.lastSeenAt ? `${ago(d.lastSeenAt)} (${dateTime(d.lastSeenAt)})` : 'Chưa từng kết nối'],
        ['Ngày đăng ký', dateTime(d.createdAt)],
      ]} />

      {detail.data ? (
        <>
          <h4 className="section-title">Dữ liệu cảm biến gần nhất</h4>
          {t ? (
            <KeyValue items={[
              ['Nhịp tim', t.heartRate ? `${num(Math.round(t.heartRate))} bpm` : t.heartRateReady === false ? 'Cảm biến chưa sẵn sàng' : '—'],
              ['Vị trí GPS', t.latitude !== null && t.latitude !== undefined ? `${dec(t.latitude, 5)}, ${dec(t.longitude, 5)}` : t.gpsReady === false ? 'Chưa bắt được GPS' : '—'],
              ['Ghi lúc', dateTime(t.recordedAt)],
              t.inUseByAnotherAccount ? ['Lưu ý', 'Đang được một tài khoản khác sử dụng'] : null,
            ]} />
          ) : <div className="muted">Không có dữ liệu trong 60 giây qua.</div>}

          <h4 className="section-title">Tài khoản đang ghép</h4>
          <Meter label="Chỗ ghép đã dùng" percent={d.maxPairings ? (pairings.length / d.maxPairings) * 100 : null}
            detail={`${num(pairings.length)} / ${num(d.maxPairings)} tài khoản`} />
          {pairings.length ? (
            <div className="table-wrap">
              <table>
                <thead><tr><th>Người dùng</th><th>Ghép lúc</th><th>Đang dùng</th><th /></tr></thead>
                <tbody>
                  {pairings.map((p) => (
                    <tr key={p.userId}>
                      <td><Person name={p.displayName} /></td>
                      <td>{date(p.pairedAt)}</td>
                      <td>{p.inUse ? <StatusBadge tone="good" text="Đang dùng" /> : '—'}</td>
                      <td className="row-actions">
                        <button type="button" className="btn sm" onClick={() => setDialog({ unpair: p })}>Gỡ</button>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          ) : <div className="muted">Chưa có tài khoản nào ghép.</div>}
          {d.currentSession ? (
            <KeyValue items={[
              ['Phiên đang dùng', `${d.currentSession.displayName ?? '—'} từ ${dateTime(d.currentSession.startedAt)}`],
              d.currentSession.runId ? ['Buổi chạy', <span className="mono">{d.currentSession.runId}</span>] : null,
            ]} />
          ) : null}
        </>
      ) : null}

      <h4 className="section-title">Lịch sử thiết bị</h4>
      <div className="toolbar">
        <Select label="Loại sự kiện" value={eventType} options={enumOptions('Mọi sự kiện', LABELS.deviceEvent)}
          onChange={(v) => { setEventType(v); setHistoryPage(0); }} />
      </div>
      <ErrorBanner error={history.error} what="Lịch sử thiết bị" />
      <div style={{ opacity: history.loading ? 0.55 : 1 }}>
        {history.data ? <Table columns={historyColumns} rows={history.data.items} rowKey={(h) => h.id} emptyText="Chưa có sự kiện" /> : null}
        <Pager page={history.data} onChange={setHistoryPage} />
      </div>

      {dialog === 'DISABLE' ? (
        <ActionDialog
          title={`Vô hiệu hóa ${d.deviceCode}`}
          message="Broker ngắt kết nối thiết bị ngay, thiết bị không đăng nhập lại được và mọi tài khoản đang ghép bị gỡ."
          confirmText="Vô hiệu hóa"
          danger
          reason={{ required: true, label: 'Lý do' }}
          successText="Đã vô hiệu hóa thiết bị"
          onConfirm={(reason) => deviceService.changeStatus(id, 'DISABLE', reason)}
          onDone={afterChange}
          onClose={() => setDialog(null)}
        />
      ) : null}
      {dialog === 'ENABLE' ? (
        <ActionDialog
          title={`Bật lại ${d.deviceCode}`}
          message="Thiết bị về trạng thái chưa ai ghép và kết nối MQTT lại được."
          confirmText="Bật lại"
          reason={{ required: false, label: 'Lý do' }}
          successText="Đã bật lại thiết bị"
          onConfirm={(reason) => deviceService.changeStatus(id, 'ENABLE', reason)}
          onDone={afterChange}
          onClose={() => setDialog(null)}
        />
      ) : null}
      {dialog === 'RESET' ? (
        <ActionDialog
          title={`Cấp lại mật khẩu MQTT cho ${d.deviceCode}`}
          message="Mật khẩu cũ hết hiệu lực, thiết bị bị ngắt và phải nạp lại firmware với mật khẩu mới. Chủ sở hữu hiện tại giữ nguyên. Mật khẩu mới chỉ hiện một lần."
          confirmText="Cấp mật khẩu mới"
          danger
          successText="Đã cấp mật khẩu MQTT mới"
          onConfirm={() => deviceService.resetCredentials(id)}
          onDone={(creds) => {
            afterChange();
            onCredentials(creds);
          }}
          onClose={() => setDialog(null)}
        />
      ) : null}
      {dialog && typeof dialog === 'object' ? (
        <ActionDialog
          title={dialog.unpair ? `Gỡ ${dialog.unpair.displayName ?? 'tài khoản'} khỏi thiết bị` : 'Gỡ mọi tài khoản khỏi thiết bị'}
          message={dialog.unpair
            ? 'Chỉ gỡ tài khoản này (giải phóng một chỗ); nếu người đó đang dùng thiết bị thì phiên sử dụng kết thúc.'
            : 'Thiết bị về trạng thái chưa ai nhận. Dùng khi có người nhận nhầm hoặc nhận trộm (mã thiết bị là địa chỉ MAC, không bí mật).'}
          confirmText="Gỡ"
          danger
          reason={{ required: true, label: 'Lý do' }}
          successText="Đã gỡ tài khoản khỏi thiết bị"
          onConfirm={(reason) => deviceService.unpair(id, dialog.unpair?.userId, reason)}
          onDone={afterChange}
          onClose={() => setDialog(null)}
        />
      ) : null}
    </Drawer>
  );
}

const TONE = { PAIRED: 'good', ONLINE: 'good', ENABLED: 'good', SESSION_STARTED: 'good', DISABLED: 'serious', LOCATION_ANOMALY: 'critical', PAIRING_REJECTED_LIMIT: 'warning' };
const toneFor = (type) => TONE[type] ?? 'neutral';
