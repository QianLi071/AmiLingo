import {Banner, Field, Icons, SubmitButton} from './controls';

/**
 * 登录二次验证（陌生设备/位置保护）：
 * 密码校验通过后服务端检测到非常用环境，向绑定邮箱发送验证码，
 * 提交 challengeId + code 完成登录；支持重发（冷却 60s）与返回重登。
 */
export default function ChallengeForm({
  maskedEmail,
  code,
  onCodeChange,
  loading,
  error,
  notice,
  cooldown,
  onResend,
  onSubmit,
  onBack,
  shaking,
}) {
  return (
    <form onSubmit={onSubmit} className={`flex flex-col gap-4 ${shaking ? 'animate-shake' : ''}`} noValidate>
      <div className="flex items-start gap-3 rounded-2xl border border-amber-500/25 bg-amber-400/[0.08] px-4 py-3 dark:border-orbit-400/25 dark:bg-orbit-400/[0.07]">
        <span className="mt-0.5 text-amber-500 dark:text-orbit-400">{Icons.shield}</span>
        <div className="text-xs leading-relaxed text-amber-700 dark:text-orbit-300">
          <p className="font-semibold">New login environment detected</p>
          <p className="mt-0.5 opacity-80">
            Verification code sent to <span className="font-mono font-semibold">{maskedEmail}</span>, enter to trust this device and complete the login.
          </p>
        </div>
      </div>

      <Field
        icon={Icons.code}
        right={
          <button
            type="button"
            onClick={onResend}
            disabled={cooldown > 0 || loading}
            className="rounded-lg px-2.5 py-1.5 text-xs font-medium text-moss-600 transition-all hover:bg-moss-600/10 disabled:cursor-not-allowed disabled:text-ink-400 dark:text-orbit-400 dark:hover:bg-orbit-400/10 dark:disabled:text-white/30"
          >
            {cooldown > 0 ? `Resend after ${cooldown}s` : 'Resend'}
          </button>
        }
      >
        <input
          className="field-input pl-11 pr-24 text-center font-mono text-lg tracking-[0.5em]"
          type="text"
          inputMode="numeric"
          autoComplete="one-time-code"
          maxLength={8}
          placeholder="······"
          value={code}
          onChange={(e) => onCodeChange(e.target.value.replace(/\D/g, ''))}
        />
      </Field>

      {error && <Banner type="error">{error}</Banner>}
      {notice && !error && <Banner type="ok">{notice}</Banner>}

      <SubmitButton loading={loading}>
        {loading ? 'Verifying' : 'Verify and login'}
      </SubmitButton>

      <button
        type="button"
        onClick={onBack}
        className="text-center text-xs text-ink-400 transition-colors hover:text-ink-700 dark:text-white/35 dark:hover:text-white/75"
      >
        ← Return to re-login
      </button>
    </form>
  );
}
