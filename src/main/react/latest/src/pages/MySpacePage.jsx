import {useCallback, useEffect, useMemo, useState} from 'react';
import {Link, useNavigate} from 'react-router-dom';
import useRafMouse from '../hooks/useRafMouse';
import {useSession} from '../hooks/useSession';
import {userApi} from '../api/user';
import ParallaxBackground from '../components/ParallaxBackground';
import Navbar from '../components/layout/Navbar';
import Footer from '../components/layout/Footer';

/**
 * My Space：个人信息查看 / 编辑 / 隐私设置。
 * 编排参考 azure_trade profile：左侧粘性导航 + 横幅渐变 + 重叠头像 + 统计行 + 面板切换。
 */

const PRIVACY_ITEMS = [
  { key: 'profilePublic', title: 'Public Profile', desc: 'Allow anyone to view your space page.' },
  { key: 'showStats', title: 'Show Stats', desc: 'Level, EXP and streak are visible to other travelers.' },
  { key: 'showBadges', title: 'Show Badges', desc: 'Display your badge wall on your profile.' },
  { key: 'showPet', title: 'Show Pet', desc: 'Let others meet your orbit companion.' },
  { key: 'searchableByEmail', title: 'Searchable by Email', desc: 'Others can find you via your email address.' },
  { key: 'searchableByPhone', title: 'Searchable by Phone', desc: 'Others can find you via your phone number.' },
];

export default function MySpacePage() {
  const containerRef = useRafMouse();
  const { user, setUser, logout } = useSession();
  const navigate = useNavigate();

  const [tab, setTab] = useState('profile'); // profile | privacy
  const [editing, setEditing] = useState(false);
  const [stats, setStats] = useState(null);
  const [privacy, setPrivacy] = useState(null);

  useEffect(() => {
    let cancelled = false;
    userApi.stats().then((s) => { if (!cancelled) setStats(s); }).catch(() => {});
    userApi.privacy().then((p) => { if (!cancelled) setPrivacy(p); }).catch(() => {});
    return () => { cancelled = true; };
  }, []);

  const displayName = (user && (user.nickname || user.name)) || 'Traveler';
  const initial = displayName.trim().charAt(0).toUpperCase() || 'A';
  const joined = user && user.createdAt
    ? new Date(user.createdAt).toLocaleDateString('en-US', { year: 'numeric', month: 'short', day: 'numeric' })
    : '—';

  const handleLogout = async () => {
    await logout();
    navigate('/login', { replace: true });
  };

  return (
    <div
      ref={containerRef}
      className="relative min-h-screen bg-cream-100 font-sans text-ink-900 transition-colors duration-700 dark:bg-space-950 dark:text-cream-100"
    >
      <ParallaxBackground />
      <Navbar />

      <main className="relative z-10 mx-auto flex w-full max-w-6xl flex-col gap-6 px-4 pb-10 pt-8 sm:px-6 md:flex-row">
        {/* 左侧粘性导航 */}
        <aside className="w-full shrink-0 md:w-56">
          <div className="glass-card sticky top-24 p-4 animate-rise-in">
            <nav className="space-y-1 text-sm">
              <SideItem active={tab === 'profile'} onClick={() => { setTab('profile'); setEditing(false); }} icon="🏠" label="My Profile" />
              <SideItem active={tab === 'privacy'} onClick={() => { setTab('privacy'); setEditing(false); }} icon="🛡️" label="Privacy Settings" />
              <SideItem active={false} onClick={() => navigate('/badges')} icon="🏅" label="My Badges" />
            </nav>
            <div className="mt-5 space-y-2 border-t border-ink-900/[0.07] pt-4 dark:border-white/[0.08]">
              <Link
                to="/"
                className="flex items-center justify-center gap-2 rounded-xl bg-ink-900/[0.04] px-4 py-2.5 text-sm font-medium text-ink-500 transition-colors hover:bg-violet-500/10 hover:text-violet-600 no-underline dark:bg-white/[0.05] dark:text-white/50 dark:hover:text-violet-300"
              >
                ← Back to Dashboard
              </Link>
              <button
                type="button"
                onClick={handleLogout}
                className="w-full rounded-xl bg-violet-500/15 px-4 py-2.5 text-sm font-semibold text-violet-700 transition-colors hover:bg-violet-500/25 dark:bg-violet-400/15 dark:text-violet-300 dark:hover:bg-violet-400/25"
              >
                🚪 Sign Out
              </button>
            </div>
          </div>
        </aside>

        {/* 右侧主区域 */}
        <section className="min-w-0 flex-1">
          {/* 资料卡：横幅 + 重叠头像 */}
          <div className="glass-card overflow-hidden p-0 animate-rise-in" style={{ animationDelay: '60ms' }}>
            <div className="relative h-44 bg-gradient-to-r from-violet-500/80 via-fuchsia-300/70 to-amber-300/80 dark:from-violet-600/50 dark:via-fuchsia-500/30 dark:to-orbit-400/40">
              <span className="absolute inset-0 bg-[radial-gradient(80%_120%_at_80%_0%,rgba(255,255,255,0.35),transparent_60%)] dark:bg-[radial-gradient(80%_120%_at_80%_0%,rgba(255,255,255,0.08),transparent_60%)]" aria-hidden="true" />
              {tab === 'profile' && !editing && (
                <button
                  type="button"
                  onClick={() => setEditing(true)}
                  className="absolute right-4 top-4 rounded-full bg-black/25 px-4 py-1.5 text-xs font-semibold text-white backdrop-blur-md transition-colors hover:bg-black/40"
                >
                  Edit Profile
                </button>
              )}
            </div>

            <div className="relative -mt-10 px-6 pb-5">
              <div className="flex h-20 w-20 items-center justify-center overflow-hidden rounded-full border-4 border-white bg-gradient-to-br from-violet-500 to-fuchsia-400 text-3xl font-black text-white shadow-lg dark:border-space-900">
                {user && user.avatarUrl ? (
                  <img src={user.avatarUrl} alt={displayName} className="h-full w-full object-cover" />
                ) : (
                  initial
                )}
              </div>

              <div className="mt-3 flex flex-wrap items-center gap-2">
                <h1 className="text-xl font-black tracking-tight text-ink-900 dark:text-cream-100">{displayName}</h1>
                <Chip>{stats ? `Lv.${stats.level}` : 'Lv.—'}</Chip>
                <Chip tone="amber">🔥 {stats ? `${stats.currentStreak} day streak` : '— streak'}</Chip>
                <Chip tone="violet">🏅 {stats ? `${stats.badgeCount} badges` : '— badges'}</Chip>
              </div>
              <p className="mt-1.5 text-xs text-ink-400 dark:text-white/40">
                {(user && user.bio) || 'No bio yet — tell the orbit who you are.'}
              </p>
              <p className="mt-1 text-xs text-ink-400/80 dark:text-white/30">
                ✉️ {(user && user.email) || 'No email bound'} · 📅 Joined {joined}
              </p>

              {/* 统计行 */}
              <div className="mt-4 flex flex-wrap items-center gap-x-8 gap-y-2 border-t border-ink-900/[0.06] pt-4 text-sm dark:border-white/[0.06]">
                <StatNum label="Total EXP" value={stats ? stats.totalExp : '—'} />
                <StatNum label="Active Days" value={stats ? stats.totalDays : '—'} />
                <StatNum label="Streak" value={stats ? stats.currentStreak : '—'} />
                <StatNum label="Badges" value={stats ? stats.badgeCount : '—'} />
              </div>
            </div>
          </div>

          {/* 面板区 */}
          <div className="mt-6 animate-rise-in" style={{ animationDelay: '120ms' }}>
            {tab === 'profile' && (
              editing ? (
                <EditProfilePanel
                  user={user}
                  onCancel={() => setEditing(false)}
                  onSaved={(updated) => { setUser(updated); setEditing(false); }}
                />
              ) : (
                <ProfileOverview user={user} joined={joined} onEdit={() => setEditing(true)} />
              )
            )}
            {tab === 'privacy' && (
              <PrivacyPanel privacy={privacy} onChange={setPrivacy} />
            )}
          </div>
        </section>
      </main>

      <Footer />
    </div>
  );
}

/* ---------- 子组件 ---------- */

function SideItem({ active, onClick, icon, label }) {
  return (
    <button
      type="button"
      onClick={onClick}
      className={`flex w-full items-center gap-3 rounded-xl px-4 py-2.5 text-left font-medium transition-colors ${
        active
          ? 'bg-violet-500/12 font-bold text-violet-700 dark:bg-violet-400/15 dark:text-violet-300'
          : 'text-ink-500 hover:bg-ink-900/[0.04] hover:text-violet-600 dark:text-white/50 dark:hover:bg-white/[0.05] dark:hover:text-violet-300'
      }`}
    >
      <span aria-hidden="true">{icon}</span>
      {label}
    </button>
  );
}

function Chip({ children, tone = 'green' }) {
  const tones = {
    green: 'bg-emerald-500/12 text-emerald-700 dark:text-emerald-300',
    amber: 'bg-amber-500/15 text-amber-700 dark:text-amber-300',
    violet: 'bg-violet-500/12 text-violet-700 dark:text-violet-300',
  };
  return (
    <span className={`rounded-full px-2.5 py-0.5 font-mono text-[10px] font-bold uppercase tracking-wider ${tones[tone]}`}>
      {children}
    </span>
  );
}

function StatNum({ label, value }) {
  return (
    <div className="flex items-baseline gap-2">
      <span className="text-lg font-black text-ink-900 dark:text-cream-100">{value}</span>
      <span className="text-xs text-ink-400 dark:text-white/40">{label}</span>
    </div>
  );
}

function InfoRow({ label, value }) {
  return (
    <div className="rounded-2xl bg-ink-900/[0.03] px-4 py-3.5 dark:bg-white/[0.04]">
      <p className="font-mono text-[9px] uppercase tracking-[0.22em] text-ink-400/80 dark:text-white/30">{label}</p>
      <p className="mt-1 break-words text-sm font-medium text-ink-900 dark:text-cream-100">{value || '—'}</p>
    </div>
  );
}

function ProfileOverview({ user, joined, onEdit }) {
  return (
    <div className="glass-card p-6">
      <div className="flex items-center justify-between">
        <h2 className="text-base font-black tracking-tight text-ink-900 dark:text-cream-100">Profile Details</h2>
        <button
          type="button"
          onClick={onEdit}
          className="rounded-xl bg-violet-500/12 px-4 py-2 text-xs font-bold text-violet-700 transition-colors hover:bg-violet-500/22 dark:bg-violet-400/15 dark:text-violet-300 dark:hover:bg-violet-400/25"
        >
          Edit
        </button>
      </div>
      <div className="mt-5 grid grid-cols-1 gap-3 sm:grid-cols-2">
        <InfoRow label="Username" value={user && user.name} />
        <InfoRow label="Nickname" value={user && user.nickname} />
        <InfoRow label="Email" value={user && user.email} />
        <InfoRow label="Phone" value={(user && user.phone) || 'Not bound'} />
        <InfoRow label="Joined" value={joined} />
        <InfoRow label="Avatar URL" value={user && user.avatarUrl} />
      </div>
      <div className="mt-3">
        <InfoRow label="Bio" value={user && user.bio} />
      </div>
    </div>
  );
}

function EditProfilePanel({ user, onCancel, onSaved }) {
  const [form, setForm] = useState({
    nickname: (user && user.nickname) || '',
    username: (user && user.name) || '',
    avatarUrl: (user && user.avatarUrl) || '',
    bio: (user && user.bio) || '',
  });
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState('');

  const set = (key) => (e) => setForm((f) => ({ ...f, [key]: e.target.value }));

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError('');
    setSaving(true);
    try {
      const updated = await userApi.updateProfile({
        nickname: form.nickname.trim(),
        username: form.username.trim(),
        avatarUrl: form.avatarUrl.trim(),
        bio: form.bio,
      });
      onSaved(updated);
    } catch (err) {
      setError(err.message || '保存失败，请稍后重试');
    } finally {
      setSaving(false);
    }
  };

  const previewName = form.nickname.trim() || form.username.trim() || 'A';

  return (
    <form onSubmit={handleSubmit} className="glass-card p-6">
      <div className="flex items-center justify-between">
        <h2 className="text-base font-black tracking-tight text-ink-900 dark:text-cream-100">Edit Profile</h2>
        <div className="flex items-center gap-2">
          <button
            type="button"
            onClick={onCancel}
            className="rounded-xl px-4 py-2 text-xs font-bold text-ink-400 transition-colors hover:text-ink-700 dark:text-white/40 dark:hover:text-white/80"
          >
            Cancel
          </button>
          <button
            type="submit"
            disabled={saving}
            className="rounded-xl bg-violet-600 px-5 py-2 text-xs font-bold text-white shadow-sm transition-all hover:bg-violet-500 hover:shadow-md active:scale-95 disabled:opacity-60"
          >
            {saving ? 'Saving…' : 'Save Changes'}
          </button>
        </div>
      </div>

      {error && (
        <p className="mt-4 rounded-xl border border-red-500/20 bg-red-500/10 px-4 py-2.5 text-xs font-medium text-red-600 dark:text-red-300">
          {error}
        </p>
      )}

      <div className="mt-5 grid grid-cols-1 gap-4 sm:grid-cols-2">
        <label className="block">
          <span className="mb-1.5 block text-xs font-semibold text-ink-500 dark:text-white/50">Nickname</span>
          <input className="field-input" value={form.nickname} onChange={set('nickname')} maxLength={32} placeholder="Up to 32 characters" />
        </label>
        <label className="block">
          <span className="mb-1.5 block text-xs font-semibold text-ink-500 dark:text-white/50">Username</span>
          <input className="field-input" value={form.username} onChange={set('username')} maxLength={32} placeholder="Letters, digits, underscore" />
        </label>
        <label className="block sm:col-span-2">
          <span className="mb-1.5 block text-xs font-semibold text-ink-500 dark:text-white/50">Avatar URL</span>
          <div className="flex items-center gap-3">
            <span className="flex h-11 w-11 shrink-0 items-center justify-center overflow-hidden rounded-xl bg-gradient-to-br from-violet-500 to-fuchsia-400 text-base font-bold text-white">
              {form.avatarUrl ? (
                <img src={form.avatarUrl} alt="avatar preview" className="h-full w-full object-cover" onError={(e) => { e.currentTarget.style.display = 'none'; }} />
              ) : (
                previewName.charAt(0).toUpperCase()
              )}
            </span>
            <input className="field-input" value={form.avatarUrl} onChange={set('avatarUrl')} placeholder="https://… or /path/in/site" />
          </div>
        </label>
        <label className="block sm:col-span-2">
          <span className="mb-1.5 block text-xs font-semibold text-ink-500 dark:text-white/50">Bio</span>
          <textarea
            className="field-input min-h-[96px] resize-y"
            value={form.bio}
            onChange={set('bio')}
            maxLength={500}
            placeholder="Tell the orbit who you are (up to 500 characters)"
          />
          <span className="mt-1 block text-right font-mono text-[10px] text-ink-400/60 dark:text-white/25">{form.bio.length}/500</span>
        </label>
      </div>
    </form>
  );
}

function PrivacyPanel({ privacy, onChange }) {
  const [savedTick, setSavedTick] = useState(false);
  const [error, setError] = useState('');

  const toggle = useCallback(async (key) => {
    if (!privacy) return;
    const next = { ...privacy, [key]: !privacy[key] };
    onChange(next); // 乐观更新
    setError('');
    try {
      const saved = await userApi.updatePrivacy({ [key]: next[key] });
      onChange(saved);
      setSavedTick(true);
      window.setTimeout(() => setSavedTick(false), 1600);
    } catch (err) {
      onChange(privacy); // 回滚
      setError(err.message || '保存失败，请稍后重试');
    }
  }, [privacy, onChange]);

  const rows = useMemo(() => PRIVACY_ITEMS, []);

  return (
    <div className="glass-card p-6">
      <div className="flex items-center justify-between">
        <div>
          <h2 className="text-base font-black tracking-tight text-ink-900 dark:text-cream-100">Privacy Settings</h2>
          <p className="mt-1 text-xs text-ink-400 dark:text-white/40">Control what other travelers can see across the orbit.</p>
        </div>
        <span
          className={`font-mono text-[10px] uppercase tracking-[0.2em] transition-opacity duration-300 ${
            savedTick ? 'text-emerald-500 opacity-100' : 'opacity-0'
          }`}
          aria-live="polite"
        >
          ✓ Saved
        </span>
      </div>

      {error && (
        <p className="mt-4 rounded-xl border border-red-500/20 bg-red-500/10 px-4 py-2.5 text-xs font-medium text-red-600 dark:text-red-300">
          {error}
        </p>
      )}

      <div className="mt-4 divide-y divide-ink-900/[0.05] dark:divide-white/[0.06]">
        {rows.map((item) => (
          <div key={item.key} className="flex items-center justify-between gap-6 py-4">
            <div className="min-w-0">
              <p className="text-sm font-bold text-ink-900 dark:text-cream-100">{item.title}</p>
              <p className="mt-0.5 text-xs leading-relaxed text-ink-400 dark:text-white/40">{item.desc}</p>
            </div>
            <Toggle
              checked={privacy ? Boolean(privacy[item.key]) : false}
              disabled={!privacy}
              onChange={() => toggle(item.key)}
              label={item.title}
            />
          </div>
        ))}
      </div>
    </div>
  );
}

function Toggle({ checked, disabled, onChange, label }) {
  return (
    <button
      type="button"
      role="switch"
      aria-checked={checked}
      aria-label={label}
      disabled={disabled}
      onClick={onChange}
      className={`relative h-7 w-12 shrink-0 rounded-full border transition-colors duration-300 disabled:opacity-40 ${
        checked
          ? 'border-violet-500/40 bg-violet-500/80 dark:border-violet-400/40 dark:bg-violet-400/70'
          : 'border-ink-900/15 bg-ink-900/[0.08] dark:border-white/15 dark:bg-white/[0.08]'
      }`}
    >
      <span
        className={`absolute top-1/2 h-5 w-5 -translate-y-1/2 rounded-full bg-white shadow transition-all duration-300 ${
          checked ? 'left-[calc(100%-1.375rem)]' : 'left-0.5'
        }`}
      />
    </button>
  );
}
