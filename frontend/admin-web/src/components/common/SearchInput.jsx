import { useEffect, useState } from 'react';
import { useDebounce } from '../../hooks/useDebounce';

/** Ô tìm kiếm gửi giá trị sau khi ngừng gõ 350 ms. */
export function SearchInput({ value, onSearch, placeholder }) {
  const [text, setText] = useState(value ?? '');
  const debounced = useDebounce(text.trim());
  useEffect(() => {
    if (debounced !== (value ?? '')) onSearch(debounced);
    // chỉ phản ứng khi người dùng gõ xong
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [debounced]);
  return (
    <input className="input" type="search" value={text} placeholder={placeholder} aria-label={placeholder} onChange={(e) => setText(e.target.value)} />
  );
}
