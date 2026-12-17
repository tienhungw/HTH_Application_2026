import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { AreaChart } from './AreaChart';
import { ColumnChart } from './ColumnChart';
import { DonutChart } from './DonutChart';
import { HBarChart } from './HBarChart';

const data = [{ label: '1/12', value: 3 }, { label: '2/12', value: 7 }, { label: '3/12', value: 0 }];

describe('biểu đồ', () => {
  it('dữ liệu về sau lần vẽ đầu (đang trống) vẫn đo được bề rộng và vẽ SVG', () => {
    const { rerender, container } = render(<ColumnChart data={[]} />);
    expect(screen.getByText('Chưa có dữ liệu')).toBeInTheDocument();
    rerender(<ColumnChart data={data} />);
    expect(container.querySelectorAll('path.mark')).toHaveLength(3);
    rerender(<AreaChart data={data} />);
    expect(container.querySelector('svg')).not.toBeNull();
  });

  it('cột: số in ở cột cao nhất và cột cuối, tooltip khi focus', async () => {
    const { container } = render(<ColumnChart data={data} unit=" buổi" />);
    expect([...container.querySelectorAll('text.val')].map((t) => t.textContent)).toEqual(['7']);
    await userEvent.tab();
    expect(document.querySelector('.tooltip')).toHaveTextContent('3 buổi');
  });

  it('vành khuyên: chú giải đủ mọi phần kể cả phần 0, kèm tỉ lệ', () => {
    render(<DonutChart entries={[{ label: 'Nam', value: 3 }, { label: 'Nữ', value: 1 }, { label: 'Khác', value: 0 }]} centerLabel="người" />);
    expect(screen.getByText('75,0%')).toBeInTheDocument();
    expect(screen.getByText('Khác')).toBeInTheDocument();
    expect(screen.getByText('4')).toBeInTheDocument();
  });

  it('thanh ngang: sắp xếp giảm dần khi sort', () => {
    const { container } = render(<HBarChart entries={[{ label: 'A', value: 1 }, { label: 'B', value: 5 }]} sort />);
    expect([...container.querySelectorAll('.hbar .name')].map((n) => n.textContent)).toEqual(['B', 'A']);
  });
});
