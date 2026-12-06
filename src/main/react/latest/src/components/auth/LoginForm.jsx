import {useState} from 'react';
import {Banner, Field, Icons, inputCls, inputClsWithRight, SubmitButton} from './controls';

/**
 * 登录表单：手机号验证码 / 邮箱密码 双通道。
 * 通道切换带滑动指示器；错误抖动；短信验证码 60s 冷却。
 */
export default function LoginForm({
  method,
  onMethodChange,
  form,
  onChange,
  loading,
  error,
  notice,
  countdown,
  onSendCode,
  onSubmit,
  shaking,
}) {
  const [showPwd, setShowPwd] = useState(false);
  const set = (key) => (e) => onChange({ ...form, [key]: e.target.value });

  return (
    <form
      onSubmit={onSubmit}
      className={`flex flex-col gap-4 ${shaking ? 'animate-shake' : ''}`}
      noValidate
    >
      {/* 登录方式切换 */}
      <div className="relative grid grid-cols-2 rounded-xl border border-ink-900/10 bg-ink-900/[0.04] p-1 dark:border-white/10 dark:bg-white/[0.05]">
        <span
          className="absolute inset-y-1 w-[calc(50%-4px)] rounded-lg bg-white shadow-sm transition-transform duration-300 ease-[cubic-bezier(.22,1,.36,1)] dark:bg-white/[0.12]"
          style={{ left: 4, transform: method === 'phone' ? 'translateX(0)' : 'translateX(100%)' }}
          aria-hidden="true"
        />
        <button
          type="button"
          onClick={() => onMethodChange('phone')}
          className={`chip-tab ${method === 'phone' ? 'text-ink-900 dark:text-white' : 'text-ink-400 hover:text-ink-700 dark:text-white/40 dark:hover:text-white/75'}`}
        >
          Mobile Phone
        </button>
        <button
          type="button"
          onClick={() => onMethodChange('email')}
          className={`chip-tab ${method === 'email' ? 'text-ink-900 dark:text-white' : 'text-ink-400 hover:text-ink-700 dark:text-white/40 dark:hover:text-white/75'}`}
        >
          Email
        </button>
      </div>

      {method === 'phone' ? (
        <>
          <Field icon={Icons.phone}>
            <input
              className={inputCls}
              type="tel"
              inputMode="numeric"
              autoComplete="tel"
              maxLength={11}
              placeholder="Phone number"
              value={form.phone}
              onChange={set('phone')}
            />
          </Field>
          <Field
            icon={Icons.code}
            right={
              <button
                type="button"
                onClick={onSendCode}
                disabled={countdown > 0 || loading}
                className="rounded-lg px-2.5 py-1.5 text-xs font-medium text-moss-600 transition-all hover:bg-moss-600/10 disabled:cursor-not-allowed disabled:text-ink-400 dark:text-orbit-400 dark:hover:bg-orbit-400/10 dark:disabled:text-white/30"
              >
                {countdown > 0 ? `Resending after ${countdown}s ` : 'Get code'}
              </button>
            }
          >
            <input
              className={inputClsWithRight}
              type="text"
              inputMode="numeric"
              autoComplete="one-time-code"
              maxLength={8}
              placeholder="Verification code"
              value={form.code}
              onChange={set('code')}
            />
          </Field>
        </>
      ) : (
        <>
          <Field icon={Icons.mail}>
            <input
              className={inputCls}
              type="email"
              autoComplete="email"
              placeholder="Email address"
              value={form.email}
              onChange={set('email')}
            />
          </Field>
          <Field
            icon={Icons.lock}
            right={
              <button
                type="button"
                onClick={() => setShowPwd((v) => !v)}
                aria-label={showPwd ? 'Hide password' : 'Show password'}
                className="rounded-lg p-1.5 text-ink-400 transition-colors hover:text-ink-700 dark:text-white/35 dark:hover:text-white/80"
              >
                {showPwd ? Icons.eyeOff : Icons.eye}
              </button>
            }
          >
            <input
              className={inputClsWithRight}
              type={showPwd ? 'text' : 'password'}
              autoComplete="current-password"
              placeholder="Password"
              value={form.password}
              onChange={set('password')}
            />
          </Field>
        </>
      )}

      {error && <Banner type="error">{error}</Banner>}
      {notice && !error && <Banner type="ok">{notice}</Banner>}

      <SubmitButton loading={loading}>
        {loading ? 'Verifying' : 'Enter the golden track'}
      </SubmitButton>

      <p className="text-center text-[11px] leading-relaxed text-ink-400 dark:text-white/30">
        {method === 'phone'
          ? 'An account will be automatically created after the unregistered mobile phone number is verified.'
          : 'When a new device or location is detected, a secondary verification via email verification code is required.'}
      </p>
    </form>
  );
}
