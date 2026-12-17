import { useId } from 'react';

/**
 * Một ô trong form: nhãn, ô nhập (input / textarea / select qua `as`), gợi ý và lỗi của trường.
 * Mọi prop khác truyền thẳng cho ô nhập.
 */
export function Field({ label, hint, error, as = 'input', required, counter, children, ...props }) {
  const id = useId();
  const Control = as;
  const length = typeof props.value === 'string' ? props.value.length : 0;
  return (
    <div className={`fieldset${error ? ' invalid' : ''}`}>
      <label htmlFor={id}>
        {label}
        {required ? <span className="req" aria-hidden="true"> *</span> : null}
      </label>
      <Control
        id={id}
        className={as === 'select' ? 'select' : 'input'}
        aria-invalid={error ? 'true' : undefined}
        aria-describedby={hint || error ? `${id}-help` : undefined}
        required={required}
        {...props}
      >
        {children}
      </Control>
      {hint || error || counter ? (
        <div id={`${id}-help`} className="field-help">
          <span className={error ? 'field-error' : undefined}>{error || hint}</span>
          {counter ? <span className="muted">{length}/{counter}</span> : null}
        </div>
      ) : null}
    </div>
  );
}
