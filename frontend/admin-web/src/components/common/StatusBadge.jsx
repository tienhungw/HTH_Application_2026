import { label, toneOf } from '../config/labels';
import { Icon } from './Icon';

const TONE_ICON = { good: 'check', warning: 'clock', serious: 'alert', critical: 'x', neutral: 'dot' };

/** Nhãn trạng thái: biểu tượng + chữ (màu chỉ là kênh phụ). Truyền group+value (enum) hoặc tone+text. */
export function StatusBadge({ group, value, tone, text }) {
  const t = tone ?? toneOf(value);
  return (
    <span className={`status ${t}`}>
      <Icon name={TONE_ICON[t] ?? 'dot'} size={12} />
      {text ?? label(group, value)}
    </span>
  );
}
