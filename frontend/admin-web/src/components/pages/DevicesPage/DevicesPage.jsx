import { useState } from 'react';
import { useApi } from '../../../hooks/useApi';
import { usePagedList } from '../../../hooks/usePagedList';
import { deviceService } from '../../../service/deviceService';
import { num } from '../../../utils/format';
import { label } from '../../config/labels';
import { Meter } from '../../charts/Meter';
import { SegmentedBar } from '../../charts/SegmentedBar';
import { Card } from '../../common/Card';
import { ErrorBanner } from '../../common/Feedback';
import { Icon } from '../../common/Icon';
import { StatTile } from '../../common/StatTile';
import { CreateDeviceDialog } from './components/CreateDeviceDialog';
import { CredentialsDialog } from './components/CredentialsDialog';
import { DeviceDrawer } from './components/DeviceDrawer';
import { DeviceTable } from './components/DeviceTable';

export default function DevicesPage() {
  const stats = useApi(deviceService.statistics);
  const list = usePagedList(deviceService.search, { keyword: '', lifecycleStatus: '', connectionStatus: '', sortBy: 'lastSeenAt', direction: 'desc' });
  const [open, setOpen] = useState(null);
  const [creating, setCreating] = useState(false);
  const [credentials, setCredentials] = useState(null);
  const reloadAll = () => {
    stats.reload();
    list.reload();
  };
  const S = stats.data;
  const life = [
    { label: label('lifecycle', 'PAIRED'), value: S?.pairedDevices ?? 0, color: 'var(--s1)' },
    { label: label('lifecycle', 'AVAILABLE'), value: S?.availableDevices ?? 0, color: 'var(--s3)' },
    { label: label('lifecycle', 'DISABLED'), value: S?.disabledDevices ?? 0, color: 'var(--s8)' },
  ];
  const conn = [
    { label: 'Trực tuyến', value: S?.onlineDevices ?? 0, color: 'var(--good)' },
    { label: 'Ngoại tuyến', value: S?.offlineDevices ?? 0, color: 'var(--ink-3)' },
  ];
  return (
    <div className="grid">
      <ErrorBanner error={stats.error} what="Thống kê thiết bị" />
      <div className="tiles">
        <StatTile label="Tổng thiết bị" value={num(S?.totalDevices)} foot="vòng đeo ESP32 + MAX30102 + GPS" />
        <StatTile label="Đang trực tuyến" value={num(S?.onlineDevices)} foot={<><b>{num(S?.pairedOnlineDevices)}</b> thiết bị đã ghép đang online</>} />
        <StatTile label="Đã ghép với người dùng" value={num(S?.pairedDevices)} />
        <StatTile label="Chưa ghép (sẵn sàng)" value={num(S?.availableDevices)} />
        <StatTile label="Bị vô hiệu hóa" value={num(S?.disabledDevices)} />
        <StatTile label="Dùng chung" value={num(S?.multiPairedDevices)} foot="ghép từ 2 tài khoản trở lên" />
      </div>
      <div className="grid g2">
        <Card title="Vòng đời thiết bị" sub="Đã ghép / sẵn sàng / vô hiệu hóa" table={{ columns: ['Trạng thái', 'Số thiết bị'], rows: life.map((x) => [x.label, num(x.value)]) }}>
          <SegmentedBar entries={life} />
        </Card>
        <Card title="Kết nối MQTT" sub="Trạng thái kết nối tới broker">
          <div className="meters">
            <Meter label="Tỉ lệ online (không tính thiết bị vô hiệu hóa)" percent={S ? Number(S.onlineRate) : null}
              detail={S ? `${num(S.onlineDevices)} / ${num(S.totalDevices - S.disabledDevices)} thiết bị` : ''} />
            <SegmentedBar entries={conn} />
          </div>
        </Card>
      </div>
      <Card
        title="Danh sách thiết bị"
        sub="Bấm một thiết bị để xem chi tiết, gỡ tài khoản, vô hiệu hóa hoặc cấp lại mật khẩu MQTT"
        tools={<button type="button" className="btn primary" onClick={() => setCreating(true)}><Icon name="plus" /> Đăng ký thiết bị</button>}
      >
        <DeviceTable list={list} onOpen={setOpen} />
      </Card>
      {open ? <DeviceDrawer device={open} onClose={() => setOpen(null)} onChanged={reloadAll} onCredentials={setCredentials} /> : null}
      {creating ? (
        <CreateDeviceDialog
          onClose={() => setCreating(false)}
          onCreated={(c) => {
            setCreating(false);
            setCredentials(c);
            reloadAll();
          }}
        />
      ) : null}
      {credentials ? <CredentialsDialog credentials={credentials} onClose={() => setCredentials(null)} /> : null}
    </div>
  );
}
