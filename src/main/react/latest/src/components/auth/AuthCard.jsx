import {useCallback, useEffect, useRef, useState} from 'react';
import logo from '../../assets/logo.png';
import {authApi, getRedirectTarget} from '../../api/auth';
import {validateCode, validateEmail, validatePassword, validatePhone,} from './validators';
import LoginForm from './LoginForm';
import RegisterForm from './RegisterForm';
import ChallengeForm from './ChallengeForm';
import {Icons} from './controls';

const CODE_COOLDOWN = 60;

/**
 * 认证主卡片：登录（手机验证码 / 邮箱密码）、注册、陌生设备二次验证。
 * 状态机与后端 AuthController 流程一一对应：
 *   login → verificationRequired ? challenge → verify → success → redirect
 *   register → success → redirect
 */
export default function AuthCard() {
  const [view, setView] = useState('login'); // login | register
  const [method, setMethod] = useState('phone'); // phone | email
  const [challenge, setChallenge] = useState(null); // { challengeId, maskedEmail }

  const [loginForm, setLoginForm] = useState({ phone: '', code: '', email: '', password: '' });
  const [registerForm, setRegisterForm] = useState({ name: '', email: '', password: '', confirm: '' });
  const [challengeCode, setChallengeCode] = useState('');

  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');
  const [countdown, setCountdown] = useState(0); // 短信验证码冷却
  const [cooldown, setCooldown] = useState(0); // 二次验证重发冷却
  const [phase, setPhase] = useState('idle'); // idle | success
  const [welcomeName, setWelcomeName] = useState('');
  const [shaking, setShaking] = useState(false);
  const redirectTimer = useRef(null);

  // 冷却计时
  useEffect(() => {
    if (countdown <= 0 && cooldown <= 0) return undefined;
    const timer = window.setInterval(() => {
      setCountdown((v) => Math.max(0, v - 1));
      setCooldown((v) => Math.max(0, v - 1));
    }, 1000);
    return () => window.clearInterval(timer);
  }, [countdown, cooldown]);

  useEffect(() => () => window.clearTimeout(redirectTimer.current), []);

  const fail = useCallback((message) => {
    setError(message);
    setNotice('');
    setShaking(true);
    window.setTimeout(() => setShaking(false), 500);
  }, []);

  const clearAlerts = useCallback(() => {
    setError('');
    setNotice('');
  }, []);

  const succeed = useCallback((user) => {
    setPhase('success');
    setWelcomeName((user && (user.nickname || user.name)) || '旅人');
    redirectTimer.current = window.setTimeout(() => {
      window.location.assign(getRedirectTarget());
    }, 1800);
  }, []);

  /** 发送手机登录验证码（POST /phone/send） */
  const handleSendCode = useCallback(async () => {
    const invalid = validatePhone(loginForm.phone.trim());
    if (invalid) return fail(invalid);
    clearAlerts();
    try {
      await authApi.sendPhoneCode(loginForm.phone.trim());
      setNotice('Verification code sent, please check your SMS');
      setCountdown(CODE_COOLDOWN);
    } catch (e) {
      fail(e.message);
    }
  }, [loginForm.phone, fail, clearAlerts]);

  /** 统一登录入口（POST /login，loginType = PHONE_CODE / EMAIL_PWD） */
  const handleLogin = useCallback(async (e) => {
    e.preventDefault();
    clearAlerts();

    let payload;
    if (method === 'phone') {
      const phone = loginForm.phone.trim();
      const code = loginForm.code.trim();
      const invalid = validatePhone(phone) || validateCode(code);
      if (invalid) return fail(invalid);
      payload = { phone, code };
    } else {
      const email = loginForm.email.trim();
      const invalid = validateEmail(email) || (loginForm.password ? null : 'Please enter password');
      if (invalid) return fail(invalid);
      payload = { email, password: loginForm.password };
    }

    setLoading(true);
    try {
      const result = method === 'phone'
        ? await authApi.loginByPhone(payload)
        : await authApi.loginByEmail(payload);

      if (result && result.verificationRequired) {
        // 陌生设备/位置：进入邮箱验证码二次验证
        setChallenge({ challengeId: result.challengeId, maskedEmail: result.maskedEmail });
        setChallengeCode('');
        setNotice('');
        setError('');
      } else {
        succeed(result && result.user);
      }
    } catch (err) {
      fail(err.message);
    } finally {
      setLoading(false);
    }
  }, [method, loginForm, fail, clearAlerts, succeed]);

  /** 二次验证提交（POST /login/verify） */
  const handleVerify = useCallback(async (e) => {
    e.preventDefault();
    clearAlerts();
    const invalid = validateCode(challengeCode);
    if (invalid) return fail(invalid);
    setLoading(true);
    try {
      const result = await authApi.verifyLogin({
        challengeId: challenge.challengeId,
        code: challengeCode,
      });
      succeed(result && result.user);
    } catch (err) {
      fail(err.message);
    } finally {
      setLoading(false);
    }
  }, [challenge, challengeCode, fail, clearAlerts, succeed]);

  /** 二次验证重发（POST /login/resend） */
  const handleResend = useCallback(async () => {
    clearAlerts();
    try {
      await authApi.resendLoginCode(challenge.challengeId);
      setNotice('Verification code has been resent');
      setCooldown(CODE_COOLDOWN);
    } catch (err) {
      fail(err.message);
    }
  }, [challenge, fail, clearAlerts]);

  /** 注册（POST /register，成功即签发 Cookie） */
  const handleRegister = useCallback(async (e) => {
    e.preventDefault();
    clearAlerts();
    const name = registerForm.name.trim();
    const email = registerForm.email.trim();
    const invalid =
      (!name ? 'Please enter username' : null) ||
      validateEmail(email) ||
      validatePassword(registerForm.password) ||
      (registerForm.password !== registerForm.confirm ? 'The passwords entered twice are inconsistent' : null);
    if (invalid) return fail(invalid);

    setLoading(true);
    try {
      const user = await authApi.register({ name, email, password: registerForm.password });
      succeed(user);
    } catch (err) {
      fail(err.message);
    } finally {
      setLoading(false);
    }
  }, [registerForm, fail, clearAlerts, succeed]);

  const switchView = (next) => {
    setView(next);
    clearAlerts();
  };

  // 中二状态行
  const statusText = phase === 'success'
    ? 'LINK ESTABLISHED :: WELCOME ABOARD'
    : loading
      ? 'AUTHENTICATING'
      : challenge
        ? 'SECURITY GATE :: AWAITING CODE'
        : error
          ? 'LINK INTERRUPTED :: RETRY'
          : 'GOLDEN ORBIT LINK :: STANDBY';

  return (
    <div className="card-tilt glass-card relative w-full max-w-[400px] px-7 py-9 animate-rise-in sm:px-9">
      {/* 顶部金色发丝线 */}
      <span className="absolute inset-x-10 top-0 h-px bg-gradient-to-r from-transparent via-orbit-400/70 to-transparent" aria-hidden="true" />
      {/* 角落装饰（中二刻印） */}
      <span className="absolute left-4 top-4 select-none font-mono text-[10px] text-ink-900/20 dark:text-white/20" aria-hidden="true">+</span>
      <span className="absolute right-4 top-4 select-none font-mono text-[10px] text-ink-900/20 dark:text-white/20" aria-hidden="true">+</span>
      <span className="absolute bottom-4 left-4 select-none font-mono text-[10px] text-ink-900/20 dark:text-white/20" aria-hidden="true">+</span>
      <span className="absolute bottom-4 right-4 select-none font-mono text-[10px] text-ink-900/20 dark:text-white/20" aria-hidden="true">+</span>

      {phase === 'success' ? (
        /* 成功跃迁态 */
        <div className="flex flex-col items-center gap-5 py-10 text-center animate-fade-in">
          <div className="relative">
            <img src={logo} alt="AmiLingo" className="h-14 w-auto animate-pulse-soft object-contain dark:drop-shadow-[0_8px_24px_rgba(238,177,78,0.45)]" />
            <span className="absolute inset-0 -z-10 animate-ping rounded-full bg-orbit-400/20" aria-hidden="true" />
          </div>
          <div>
            <p className="text-lg font-bold text-ink-900 dark:text-white">Authentication successful</p>
            <p className="mt-1 text-sm text-ink-500 dark:text-white/50">
              {welcomeName}, is leaping to the golden orbit...
            </p>
          </div>
          <span className="h-1 w-40 overflow-hidden rounded-full bg-ink-900/10 dark:bg-white/10">
            <span className="block h-full w-full origin-left animate-[progress_1.8s_linear_forwards] bg-moss-600 dark:bg-orbit-400" style={{ animationName: 'progressBar' }} />
          </span>
          <style>{'@keyframes progressBar { from { transform: scaleX(0); } to { transform: scaleX(1); } }'}</style>
        </div>
      ) : (
        <>
          {/* 头部：Logo 字标 + 标语 */}
          <div className="mb-7 flex flex-col items-center gap-3 text-center">
            <div className="relative px-2">
              <img
                src={logo}
                alt="AmiLingo Golden Orbit"
                className="h-14 w-auto object-contain brightness-[0.8] contrast-[1.1] transition-transform duration-500 hover:scale-[1.04] hover:-rotate-1 dark:h-16 dark:brightness-110 dark:drop-shadow-[0_10px_28px_rgba(238,177,78,0.45)]"
              />
              <span className="absolute -right-1 -top-2 text-orbit-500 dark:text-orbit-300 animate-twinkle" aria-hidden="true">
                {Icons.spark}
              </span>
            </div>
            <div>
              <h1 className="sr-only">AmiLingo</h1>
              <p className="text-xs tracking-wide text-ink-400 dark:text-white/40">
                Enter the golden track and set off to the sea of ​​​​languages
              </p>
            </div>
          </div>

          {challenge ? (
            <ChallengeForm
              maskedEmail={challenge.maskedEmail}
              code={challengeCode}
              onCodeChange={setChallengeCode}
              loading={loading}
              error={error}
              notice={notice}
              cooldown={cooldown}
              onResend={handleResend}
              onSubmit={handleVerify}
              onBack={() => { setChallenge(null); clearAlerts(); }}
              shaking={shaking}
            />
          ) : (
            <>
              {/* 登录 / 注册 切换 */}
              <div className="relative mb-6 grid grid-cols-2 rounded-xl border border-ink-900/10 bg-ink-900/[0.04] p-1 dark:border-white/10 dark:bg-white/[0.05]">
                <span
                  className="absolute inset-y-1 w-[calc(50%-4px)] rounded-lg bg-white shadow-sm transition-transform duration-300 ease-[cubic-bezier(.22,1,.36,1)] dark:bg-white/[0.12]"
                  style={{ left: 4, transform: view === 'login' ? 'translateX(0)' : 'translateX(100%)' }}
                  aria-hidden="true"
                />
                <button
                  type="button"
                  onClick={() => switchView('login')}
                  className={`chip-tab ${view === 'login' ? 'text-ink-900 dark:text-white' : 'text-ink-400 hover:text-ink-700 dark:text-white/40 dark:hover:text-white/75'}`}
                >
                  Login
                </button>
                <button
                  type="button"
                  onClick={() => switchView('register')}
                  className={`chip-tab ${view === 'register' ? 'text-ink-900 dark:text-white' : 'text-ink-400 hover:text-ink-700 dark:text-white/40 dark:hover:text-white/75'}`}
                >
                  Register
                </button>
              </div>

              {view === 'login' ? (
                <LoginForm
                  method={method}
                  onMethodChange={(m) => { setMethod(m); clearAlerts(); }}
                  form={loginForm}
                  onChange={setLoginForm}
                  loading={loading}
                  error={error}
                  notice={notice}
                  countdown={countdown}
                  onSendCode={handleSendCode}
                  onSubmit={handleLogin}
                  shaking={shaking}
                />
              ) : (
                <RegisterForm
                  form={registerForm}
                  onChange={setRegisterForm}
                  loading={loading}
                  error={error}
                  onSubmit={handleRegister}
                  shaking={shaking}
                />
              )}
            </>
          )}
        </>
      )}

      {/* 中二状态行 */}
      <div className="mt-7 flex items-center justify-center gap-2" aria-live="polite">
        <span
          className={`h-1.5 w-1.5 rounded-full ${
            phase === 'success'
              ? 'bg-moss-600 dark:bg-orbit-400'
              : error
                ? 'bg-red-500'
                : 'bg-moss-600/70 animate-pulse-soft dark:bg-orbit-400/80'
          }`}
        />
        <p className="font-mono text-[10px] uppercase tracking-[0.22em] text-ink-400 dark:text-white/35">
          {statusText}
          <span className="animate-blink">_</span>
        </p>
      </div>
    </div>
  );
}
