import React, { useCallback, useEffect, useMemo, useState } from 'react';
import { Button } from '@astryxdesign/core/Button';
import { Card } from '@astryxdesign/core/Card';
import { Badge } from '@astryxdesign/core/Badge';
import { Theme } from '@astryxdesign/core/theme';
import { neutralTheme } from '@astryxdesign/theme-neutral/built';

const emptySnapshot = {
  brainReady: false,
  routerReady: false,
  bridgeReady: false,
  voiceAvailable: false,
  automationReady: false,
  executionActive: false,
  executionState: 'IDLE',
  lastCommand: '',
  lastMessage: 'Waiting for a command.',
  lastResult: '',
  lastResultSuccess: null,
  awaitingConfirmation: false,
  focus: { hasAccess: false, activeMode: '', activeTitle: '', currentFilterLabel: 'Unknown', modes: { items: [] } },
};

const native = () => window.OmepikyaAndroid;

function callNative(method, ...args) {
  const bridge = native();
  if (!bridge || typeof bridge[method] !== 'function') {
    return false;
  }
  bridge[method](...args);
  return true;
}

function greeting() {
  const hour = new Date().getHours();
  if (hour < 12) return 'Good morning';
  if (hour < 18) return 'Good afternoon';
  return 'Good evening';
}

function timeLabel() {
  return new Intl.DateTimeFormat(undefined, {
    weekday: 'long',
    month: 'long',
    day: 'numeric',
  }).format(new Date());
}

function StatusRow({ title, ready, detail }) {
  return (
    <div className="status-row">
      <div className="status-copy">
        <span className="status-dot" data-ready={ready ? 'true' : 'false'} />
        <span className="status-title">{title}</span>
        {detail ? <span className="status-detail">{detail}</span> : null}
      </div>
      <span className="status-value">{ready ? 'Ready' : 'Unavailable'}</span>
    </div>
  );
}

function QuickAction({ symbol, title, description, onClick }) {
  return (
    <button className="quick-action" type="button" onClick={onClick}>
      <span className="quick-symbol" aria-hidden="true">{symbol}</span>
      <span className="quick-copy">
        <strong>{title}</strong>
        <small>{description}</small>
      </span>
      <span className="quick-arrow" aria-hidden="true">↗</span>
    </button>
  );
}

function PendingConfirmation({ visible }) {
  if (!visible) return null;
  return (
    <Card className="confirmation-card" padding={4}>
      <div className="confirmation-heading">
        <span className="confirmation-symbol" aria-hidden="true">!</span>
        <div>
          <p className="eyebrow">YOUR APPROVAL IS NEEDED</p>
          <h2>Confirm this action?</h2>
        </div>
      </div>
      <p className="body-copy">
        Omepikya is waiting for your decision before continuing. Review the action
        in the command details, then confirm or cancel it.
      </p>
      <div className="confirmation-actions">
        <Button
          label="Confirm"
          variant="primary"
          size="lg"
          onClick={() => callNative('confirmPendingCommand', true)}
        />
        <Button
          label="Cancel"
          variant="secondary"
          size="lg"
          onClick={() => callNative('confirmPendingCommand', false)}
        />
      </div>
    </Card>
  );
}

function CommandComposer({ value, onChange, onExecute, onPlan, onVoice, busy }) {
  return (
    <section className="composer">
      <div className="composer-eyebrow">COMMAND</div>
      <input
        aria-label="Type a command for Omepikya"
        autoComplete="off"
        value={value}
        onChange={event => onChange(event.target.value)}
        onKeyDown={event => {
          if (event.key === 'Enter' && !event.shiftKey) {
            event.preventDefault();
            onExecute();
          }
        }}
        placeholder="Ask Omepikya to do something…"
      />
      <div className="composer-actions">
        <Button
          label="Execute"
          variant="primary"
          size="lg"
          isLoading={busy}
          isDisabled={!value.trim()}
          onClick={onExecute}
        />
        <Button
          label="Plan"
          variant="secondary"
          size="lg"
          isDisabled={!value.trim() || busy}
          onClick={onPlan}
        />
        <Button
          label="Voice"
          variant="secondary"
          size="lg"
          onClick={onVoice}
        />
      </div>
      <p className="composer-hint">Sensitive actions still require your confirmation.</p>
    </section>
  );
}

function HomeView({ snapshot, command, setCommand, onExecute, onPlan, onVoice, onNavigate }) {
  const statusCount = [
    snapshot.brainReady,
    snapshot.routerReady,
    snapshot.bridgeReady,
    snapshot.automationReady,
  ].filter(Boolean).length;

  return (
    <div className="screen-stack">
      <div className="welcome-block">
        <div>
          <p className="eyebrow">{timeLabel()}</p>
          <h1>{greeting()}.</h1>
          <p className="welcome-copy">Your phone, thoughtfully under control.</p>
        </div>
        <Badge label="OMEPIKYA" variant="blue" />
      </div>

      <Card className="command-card" padding={4}>
        <div className="card-heading">
          <div>
            <p className="eyebrow">COMMAND CENTER</p>
            <h2>What can I help with?</h2>
          </div>
          <span className="card-mark" aria-hidden="true">✳</span>
        </div>
        <CommandComposer
          value={command}
          onChange={setCommand}
          onExecute={onExecute}
          onPlan={onPlan}
          onVoice={onVoice}
          busy={snapshot.executionActive}
        />
        <div className="suggestion-row">
          {[
            ['Open Settings', 'open settings'],
            ['Turn on Wi-Fi', 'turn on wifi'],
            ['Open YouTube', 'open youtube'],
            ['What time is it?', 'what time is it'],
          ].map(([label, value]) => (
            <button
              className="suggestion-chip"
              type="button"
              key={value}
              onClick={() => {
                setCommand(value);
                callNative('executeCommand', value);
              }}
            >
              {label}
            </button>
          ))}
        </div>
      </Card>

      <PendingConfirmation visible={snapshot.awaitingConfirmation} />

      <section className="section-block">
        <div className="section-heading">
          <div>
            <p className="eyebrow">YOUR PHONE</p>
            <h2>Everyday controls</h2>
          </div>
          <span className="section-count">04</span>
        </div>
        <div className="quick-grid">
          <QuickAction
            symbol="◷"
            title="Screen time"
            description="Usage today and this week"
            onClick={() => onNavigate('screenTime')}
          />
          <QuickAction
            symbol="◐"
            title="Focus modes"
            description="Quiet time, sleep and work"
            onClick={() => onNavigate('focus')}
          />
          <QuickAction
            symbol="◉"
            title="Focus timer"
            description="Start a timed focus block"
            onClick={() => callNative('openFocusTimer')}
          />
          <QuickAction
            symbol="✧"
            title="Talk to Tiny"
            description="Chat with your assistant"
            onClick={() => callNative('openTinyChat')}
          />
        </div>
      </section>

      <Card className="status-card" padding={4}>
        <div className="section-heading compact">
          <div>
            <p className="eyebrow">SYSTEM STATUS</p>
            <h2>Omepikya services</h2>
          </div>
          <Badge
            label={`${statusCount}/4 ready`}
            variant={statusCount === 4 ? 'success' : 'neutral'}
          />
        </div>
        <div className="status-list">
          <StatusRow title="Command Brain" ready={snapshot.brainReady} />
          <StatusRow title="Action Router" ready={snapshot.routerReady} />
          <StatusRow title="System Bridge" ready={snapshot.bridgeReady} />
          <StatusRow title="Automation Core" ready={snapshot.automationReady} />
          <StatusRow title="Voice Engine" ready={snapshot.voiceAvailable} detail="On-device availability depends on Android speech services" />
        </div>
      </Card>

      <section className="section-block latest-block">
        <div className="section-heading compact">
          <div>
            <p className="eyebrow">LATEST ACTIVITY</p>
            <h2>Command console</h2>
          </div>
          <Button label="Open" variant="ghost" size="sm" onClick={() => onNavigate('command')} />
        </div>
        <Card className="console-card" padding={4}>
          <div className="console-top">
            <Badge
              label={snapshot.executionActive ? 'Executing' : snapshot.executionState || 'Ready'}
              variant={snapshot.executionActive ? 'info' : snapshot.lastResultSuccess === false ? 'error' : 'success'}
            />
            <span className="console-time">{snapshot.lastCommand ? 'Most recent command' : 'Waiting for input'}</span>
          </div>
          <p className="console-command">{snapshot.lastCommand || 'Your next command will appear here.'}</p>
          <p className="console-message">{snapshot.lastMessage || 'Waiting for a command.'}</p>
        </Card>
      </section>
    </div>
  );
}

function CommandView({ snapshot, command, setCommand, onExecute, onPlan, onVoice }) {
  return (
    <div className="screen-stack">
      <div className="page-title">
        <p className="eyebrow">OMEPIKYA / TOOLS</p>
        <h1>Command Center</h1>
        <p>Describe the task. Review the plan. Confirm sensitive actions.</p>
      </div>
      <Card padding={4}>
        <CommandComposer
          value={command}
          onChange={setCommand}
          onExecute={onExecute}
          onPlan={onPlan}
          onVoice={onVoice}
          busy={snapshot.executionActive}
        />
      </Card>
      <PendingConfirmation visible={snapshot.awaitingConfirmation} />
      <Card className="console-card" padding={4}>
        <div className="console-top">
          <Badge label={snapshot.executionActive ? 'Executing' : snapshot.executionState || 'Ready'}
            variant={snapshot.executionActive ? 'info' : snapshot.lastResultSuccess === false ? 'error' : 'success'} />
          {snapshot.executionActive ? (
            <Button label="Cancel execution" variant="destructive" size="sm"
              onClick={() => callNative('cancelExecution')} />
          ) : null}
        </div>
        <div className="console-detail">
          <span className="detail-label">COMMAND</span>
          <strong>{snapshot.lastCommand || 'No command submitted yet'}</strong>
        </div>
        <div className="console-detail">
          <span className="detail-label">CURRENT STEP</span>
          <strong>{snapshot.currentStep || 'Waiting'}</strong>
        </div>
        <div className="console-detail">
          <span className="detail-label">RESULT</span>
          <strong>{snapshot.lastResult || snapshot.lastMessage || 'Ready for a command.'}</strong>
        </div>
      </Card>
      <div className="action-grid">
        <QuickAction symbol="◴" title="Command history" description="Review recent activity"
          onClick={() => callNative('openHistory')} />
        <QuickAction symbol="⌘" title="Automations" description="Manage scheduled actions"
          onClick={() => callNative('openAutomations')} />
        <QuickAction symbol="?" title="Help & commands" description="Browse command examples"
          onClick={() => callNative('openHelp')} />
        <QuickAction symbol="⚙" title="Phone settings" description="Open Android settings"
          onClick={() => callNative('openPhoneSettings')} />
      </div>
    </div>
  );
}

function ScreenTimeView({ data, onRefresh }) {
  const hasAccess = data?.hasAccess === true;
  const week = Array.isArray(data?.week) ? data.week : [];
  const apps = Array.isArray(data?.apps) ? data.apps : [];
  const maxDay = Math.max(1, ...week.map(day => Number(day.durationMillis) || 0));

  return (
    <div className="screen-stack">
      <div className="page-title">
        <p className="eyebrow">DIGITAL WELLBEING / USAGE</p>
        <h1>Your time, in view.</h1>
        <p>A clear picture of how your attention is distributed across the week.</p>
      </div>

      {!hasAccess ? (
        <Card className="permission-card" padding={4}>
          <div className="permission-symbol">◷</div>
          <p className="eyebrow">ANDROID PERMISSION</p>
          <h2>Usage Access is needed</h2>
          <p className="body-copy">
            Android keeps app-usage data private until you explicitly enable Usage Access.
            Omepikya only reads the usage totals needed for this dashboard.
          </p>
          <Button label="Open Usage Access settings" variant="primary" width="100%"
            onClick={() => callNative('openUsageAccessSettings')} />
          <Button label="Check permission again" variant="ghost" width="100%" onClick={onRefresh} />
        </Card>
      ) : (
        <>
          <Card className="usage-total-card" padding={4}>
            <div className="console-top">
              <p className="eyebrow">TODAY'S SCREEN TIME</p>
              <Badge label="Today" variant="blue" />
            </div>
            <div className="usage-total">{data.totalLabel || 'No data yet'}</div>
            <p className="usage-caption">From midnight until now</p>
          </Card>

          <Card className="usage-week-card" padding={4}>
            <div className="section-heading compact">
              <div>
                <p className="eyebrow">LAST 7 DAYS</p>
                <h2>{data.weekTotalLabel || 'Usage history'}</h2>
              </div>
              <span className="section-count">WEEK</span>
            </div>
            <div className="usage-chart" role="img" aria-label="Screen time by day for the last seven days">
              {week.map(day => {
                const duration = Math.max(0, Number(day.durationMillis) || 0);
                const height = duration === 0 ? 5 : Math.max(8, Math.round((duration / maxDay) * 100));
                return (
                  <div className="usage-day" key={day.label}>
                    <div className="usage-bar-track">
                      <div className="usage-bar" data-today={day.isToday ? 'true' : 'false'}
                        style={{ height: `${height}%` }} />
                    </div>
                    <span className="usage-day-label" data-today={day.isToday ? 'true' : 'false'}>
                      {day.label}
                    </span>
                  </div>
                );
              })}
            </div>
          </Card>

          <section className="section-block">
            <div className="section-heading">
              <div>
                <p className="eyebrow">APP BREAKDOWN</p>
                <h2>Where your time went</h2>
              </div>
              <span className="section-count">{apps.length.toString().padStart(2, '0')}</span>
            </div>
            {apps.length ? (
              <div className="usage-app-list">
                {apps.map((app, index) => (
                  <div className="usage-app-row" key={app.packageName || app.name}>
                    <span className="usage-app-rank">{String(index + 1).padStart(2, '0')}</span>
                    <div className="usage-app-copy">
                      <strong>{app.name}</strong>
                      <small>{app.packageName}</small>
                    </div>
                    <span className="usage-app-duration">{app.durationLabel}</span>
                  </div>
                ))}
              </div>
            ) : (
              <Card padding={4}>
                <p className="body-copy">No app screen time has been recorded today yet.</p>
              </Card>
            )}
          </section>
          <p className="focus-note">{data.message || 'Usage data is provided by Android.'}</p>
          <Button label="Refresh usage" variant="ghost" width="100%" onClick={onRefresh} />
        </>
      )}
    </div>
  );
}

const focusModes = [
  { id: 'dnd', title: 'Do Not Disturb', description: 'Silence calls, alerts and other interruptions.', symbol: '◐' },
  { id: 'sleep', title: 'Sleep', description: 'Allow alarms while silencing other interruptions.', symbol: '☾' },
  { id: 'reduce', title: 'Reduce Interruptions', description: 'Allow only priority interruptions configured in Android.', symbol: '◇' },
  { id: 'work', title: 'Work', description: 'Keep priority interruptions while you focus on work.', symbol: '▣' },
  { id: 'personal', title: 'Personal time', description: 'Keep only priority interruptions during your personal reset.', symbol: '♡' },
];

function FocusView({ focus }) {
  const hasAccess = focus?.hasAccess === true;
  const activeMode = focus?.activeMode || '';
  const activeTitle = focus?.activeTitle || '';
  const externallyChanged = focus?.modeChangedOutsideOmepikya === true;

  return (
    <div className="screen-stack">
      <div className="page-title">
        <p className="eyebrow">DIGITAL WELLBEING / FOCUS</p>
        <h1>Make room to focus.</h1>
        <p>Set the level of interruption that fits the moment.</p>
      </div>

      <Card className="focus-status-card" padding={4}>
        <div className="section-heading compact">
          <div>
            <p className="eyebrow">CURRENT PHONE SETTING</p>
            <h2>{hasAccess && activeTitle ? activeTitle : 'Notification profile'}</h2>
          </div>
          <Badge label={hasAccess ? (activeTitle ? 'Active' : 'Available') : 'Access needed'}
            variant={hasAccess ? (externallyChanged ? 'warning' : 'success') : 'neutral'} />
        </div>
        <p className="focus-status-copy">
          {hasAccess
            ? (externallyChanged
              ? `Android is currently using ${focus.currentFilterLabel}. This differs from the last Omepikya mode selected.`
              : `Android interruption filter: ${focus.currentFilterLabel || 'Unknown'}.`)
            : 'Grant Do Not Disturb access before Omepikya can change Android interruption settings.'}
        </p>
        {!hasAccess ? (
          <Button label="Grant Do Not Disturb access" variant="primary" width="100%"
            onClick={() => callNative('openFocusAccessSettings')} />
        ) : activeMode ? (
          <Button label="Turn off focus mode" variant="secondary" width="100%"
            onClick={() => callNative('turnOffFocusMode')} />
        ) : null}
      </Card>

      <section className="section-block">
        <div className="section-heading">
          <div>
            <p className="eyebrow">YOUR MODES</p>
            <h2>Choose a profile</h2>
          </div>
          <span className="section-count">05</span>
        </div>
        <div className="focus-mode-list">
          {focusModes.map(mode => {
            const selected = hasAccess && activeMode === mode.id;
            return (
              <div className="focus-mode-row" key={mode.id}>
                <span className="focus-mode-symbol" aria-hidden="true">{mode.symbol}</span>
                <div className="focus-mode-copy">
                  <strong>{mode.title}</strong>
                  <small>{mode.description}</small>
                </div>
                <Button label={selected ? 'Active' : 'Set'} variant={selected ? 'primary' : 'secondary'}
                  size="sm" isDisabled={selected}
                  onClick={() => callNative('setFocusMode', mode.id)} />
              </div>
            );
          })}
        </div>
      </section>

      <section className="section-block">
        <div className="section-heading">
          <div>
            <p className="eyebrow">FOCUS TOOLS</p>
            <h2>Build a routine</h2>
          </div>
        </div>
        <div className="quick-grid">
          <QuickAction symbol="◷" title="Focus timer" description="25, 45, 60 or 90 minutes"
            onClick={() => callNative('openFocusTimer')} />
          <QuickAction symbol="▦" title="Weekly schedule" description="Repeat on selected days"
            onClick={() => callNative('openFocusSchedule')} />
        </div>
      </section>
      <div className="focus-note">
        These profiles change Android's interruption filter only. They do not block apps or selectively mute people inside third-party apps.
      </div>
    </div>
  );
}

function ActivityView() {
  return (
    <div className="screen-stack">
      <div className="page-title">
        <p className="eyebrow">YOUR ACTIVITY</p>
        <h1>Everything in one place.</h1>
        <p>Pick up where you left off.</p>
      </div>
      <div className="activity-list">
        <QuickAction symbol="↻" title="Command history" description="Your recent commands and results"
          onClick={() => callNative('openHistory')} />
        <QuickAction symbol="◷" title="Automations" description="Scheduled actions and routines"
          onClick={() => callNative('openAutomations')} />
        <QuickAction symbol="✧" title="Tiny assistant" description="Continue a conversation"
          onClick={() => callNative('openTinyChat')} />
        <QuickAction symbol="?" title="Help & commands" description="Learn what Omepikya can do"
          onClick={() => callNative('openHelp')} />
      </div>
    </div>
  );
}

const navItems = [
  { id: 'home', label: 'Home', symbol: '⌂' },
  { id: 'command', label: 'Command', symbol: '⌘' },
  { id: 'screenTime', label: 'Time', symbol: '◷' },
  { id: 'focus', label: 'Focus', symbol: '◐' },
  { id: 'activity', label: 'Activity', symbol: '▤' },
];

export default function App() {
  const [view, setView] = useState(() => {
    const requested = new URLSearchParams(window.location.search).get('screen');
    return ['home', 'command', 'screenTime', 'focus', 'activity'].includes(requested)
      ? requested
      : 'home';
  });
  const [command, setCommand] = useState('');
  const [snapshot, setSnapshot] = useState(emptySnapshot);
  const [screenTime, setScreenTime] = useState({ hasAccess: false, totalLabel: 'Loading…', week: [], apps: [] });
  const [connection, setConnection] = useState('Connecting to Android');

  const readSnapshot = useCallback(() => {
    const bridge = native();
    if (!bridge || typeof bridge.getSnapshot !== 'function') {
      setConnection('Android bridge unavailable');
      return;
    }
    try {
      const next = JSON.parse(bridge.getSnapshot());
      setSnapshot(current => ({ ...current, ...next }));
      setConnection('Connected to Android');
    } catch {
      setConnection('Waiting for Android');
    }
  }, []);

  useEffect(() => {
    readSnapshot();
    const timer = window.setInterval(readSnapshot, 1200);
    window.omepikyaUi = {
      handleNativeEvent: next => {
        try {
          const parsed = typeof next === 'string' ? JSON.parse(next) : next;
          setSnapshot(current => ({ ...current, ...parsed }));
        } catch {
          readSnapshot();
        }
      },
    };
    return () => {
      window.clearInterval(timer);
      delete window.omepikyaUi;
    };
  }, [readSnapshot]);

  const readScreenTime = useCallback(() => {
    const bridge = native();
    if (!bridge || typeof bridge.getScreenTimeSnapshot !== 'function') return;
    try {
      setScreenTime(JSON.parse(bridge.getScreenTimeSnapshot()));
    } catch {
      setScreenTime(current => ({ ...current, message: 'Unable to read screen time from Android.' }));
    }
  }, []);

  useEffect(() => {
    if (view !== 'screenTime') return undefined;
    readScreenTime();
    const timer = window.setInterval(readScreenTime, 15000);
    return () => window.clearInterval(timer);
  }, [view, readScreenTime]);

  const runCommand = useCallback(() => {
    const value = command.trim();
    if (!value) return;
    if (callNative('executeCommand', value)) {
      setView('command');
      setCommand('');
      readSnapshot();
    } else {
      setConnection('Android bridge unavailable');
    }
  }, [command, readSnapshot]);

  const planCommand = useCallback(() => {
    const value = command.trim();
    if (!value) return;
    if (callNative('planCommand', value)) {
      setView('command');
      readSnapshot();
    } else {
      setConnection('Android bridge unavailable');
    }
  }, [command, readSnapshot]);

  const startVoice = useCallback(() => {
    if (!callNative('startVoice')) {
      setConnection('Android bridge unavailable');
    }
  }, []);

  const activeTitle = useMemo(
    () => navItems.find(item => item.id === view)?.label ?? 'Home',
    [view],
  );

  return (
    <Theme theme={neutralTheme} mode="dark">
      <div className="omepikya-app">
        <header className="app-header">
          <button className="brand-lockup" type="button" onClick={() => setView('home')}>
            <span className="brand-symbol" aria-hidden="true">✳</span>
            <span className="brand-words">
              <strong>OMEPIKYA</strong>
              <small>COMMAND CENTER</small>
            </span>
          </button>
          <div className="header-actions">
            <span className="connection-indicator" title={connection} data-connected={connection === 'Connected to Android'} />
            <button className="settings-button" aria-label="Open phone settings" type="button"
              onClick={() => callNative('openPhoneSettings')}>⚙</button>
          </div>
        </header>

        <main className="app-main" key={view}>
          {view === 'home' ? (
            <HomeView snapshot={snapshot} command={command} setCommand={setCommand}
              onExecute={runCommand} onPlan={planCommand} onVoice={startVoice} onNavigate={setView} />
          ) : null}
          {view === 'command' ? (
            <CommandView snapshot={snapshot} command={command} setCommand={setCommand}
              onExecute={runCommand} onPlan={planCommand} onVoice={startVoice} />
          ) : null}
          {view === 'screenTime' ? <ScreenTimeView data={screenTime} onRefresh={readScreenTime} /> : null}
          {view === 'focus' ? <FocusView focus={snapshot.focus} /> : null}
          {view === 'activity' ? <ActivityView /> : null}
        </main>

        <nav className="bottom-navigation" aria-label="Main navigation">
          {navItems.map(item => (
            <button key={item.id} type="button" className="nav-item"
              data-active={view === item.id ? 'true' : 'false'}
              aria-current={view === item.id ? 'page' : undefined}
              onClick={() => setView(item.id)}>
              <span className="nav-symbol" aria-hidden="true">{item.symbol}</span>
              <span>{item.label}</span>
            </button>
          ))}
        </nav>
        <div className="safe-bottom" />
      </div>
    </Theme>
  );
}
