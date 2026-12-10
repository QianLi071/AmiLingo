import {useState} from 'react';
import {Banner, Field, Icons, inputCls, inputClsWithRight, SubmitButton} from './controls';

/**
 * 注册表单：用户名 + 邮箱 + 密码（8-32 位字母+数字）+ 确认密码。
 * 成功即由服务端签发登录 Cookie，与登录成功走同一跳转逻辑。
 */
export default function RegisterForm({ form, onChange, loading, error, onSubmit, shaking }) {
  const [showPwd, setShowPwd] = useState(false);
  const set = (key) => (e) => onChange({ ...form, [key]: e.target.value });

  const strength = (() => {
    const p = form.password || '';
    if (!p) return 0;
    let s = 0;
    if (p.length >= 8) s += 1;
    if (/[a-z]/.test(p) && /[A-Z]/.test(p)) s += 1;
    if (/\d/.test(p)) s += 1;
    if (p.length >= 14) s += 1;
    return s;
  })();

  return (
    <form onSubmit={onSubmit} className={`flex flex-col gap-4 ${shaking ? 'animate-shake' : ''}`} noValidate>
      <Field icon={Icons.user}>
        <input
          className={inputCls}
          type="text"
          autoComplete="username"
          maxLength={32}
          placeholder="Username (will be shown to other travelers)"
          value={form.name}
          onChange={set('name')}
        />
      </Field>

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

      <div className="flex flex-col gap-2">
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
            autoComplete="new-password"
            placeholder="Password: 8-32 characters, including letters and numbers"
            value={form.password}
            onChange={set('password')}
          />
        </Field>
        {/* 密码强度指示 */}
        <div className="flex items-center gap-1.5 px-1" aria-hidden="true">
          {[1, 2, 3, 4].map((i) => (
            <span
              key={i}
              className={`h-1 flex-1 rounded-full transition-all duration-500 ${
                strength >= i
                  ? i <= 2
                    ? 'bg-amber-400'
                    : 'bg-moss-600 dark:bg-orbit-400'
                  : 'bg-ink-900/10 dark:bg-white/10'
              }`}
            />
          ))}
        </div>
      </div>

      <Field icon={Icons.shield}>
        <input
          className={inputCls}
          type={showPwd ? 'text' : 'password'}
          autoComplete="new-password"
          placeholder="Confirm password"
          value={form.confirm}
          onChange={set('confirm')}
        />
      </Field>

      {error && <Banner type="error">{error}</Banner>}

      <SubmitButton loading={loading}>
        {loading ? 'Creating account' : 'Start · Create account'}
      </SubmitButton>

      <p className="text-center text-[11px] leading-relaxed text-ink-400 dark:text-white/30">
        Register to agree to the exploration protocol; successful registration will log in and redirect to the home page
      </p>
    </form>
  );
}
