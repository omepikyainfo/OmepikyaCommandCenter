import React, { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import { Button } from '@astryxdesign/core/Button';
import { Card } from '@astryxdesign/core/Card';
import { Badge } from '@astryxdesign/core/Badge';
import { Switch } from '@astryxdesign/core/Switch';
import { TextInput } from '@astryxdesign/core/TextInput';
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
  focusTools: {
    timer: { state: 'idle', remainingMillis: 0, remainingLabel: '25:00', durationMinutes: 25, presets: [25, 45, 60, 90] },
    schedule: { enabled: false, daysMask: 31, hour: 9, minute: 0, durationMinutes: 25, daysLabel: 'Mon, Tue, Wed, Thu, Fri', timeLabel: '9:00 AM', nextTriggerLabel: '' },
  },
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
            onClick={() => onNavigate('focusTimer')}
          />
          <QuickAction
            symbol="✧"
            title="Talk to Tiny"
            description="Chat with your assistant"
            onClick={() => onNavigate('tiny')}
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

function CommandView({ snapshot, command, setCommand, onExecute, onPlan, onVoice, onNavigate }) {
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
          onClick={() => onNavigate('history')} />
        <QuickAction symbol="⌘" title="Automations" description="Manage scheduled actions"
          onClick={() => onNavigate('automations')} />
        <QuickAction symbol="?" title="Help & commands" description="Browse command examples"
          onClick={() => onNavigate('help')} />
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

function FocusView({ focus, focusTools, onNavigate }) {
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
            onClick={() => onNavigate('focusTimer')} />
          <QuickAction symbol="▦" title="Weekly schedule" description="Repeat on selected days"
            onClick={() => onNavigate('focusSchedule')} />
        </div>
      </section>
      <div className="focus-note">
        These profiles change Android's interruption filter only. They do not block apps or selectively mute people inside third-party apps.
      </div>
    </div>
  );
}

function FocusTimerView({ timer, onNavigate }) {
  const presets = Array.isArray(timer?.presets) && timer.presets.length
    ? timer.presets.map(Number).filter(value => Number.isFinite(value) && value > 0)
    : [25, 45, 60, 90];
  const [selectedMinutes, setSelectedMinutes] = useState(
    Number(timer?.durationMinutes) > 0 ? Number(timer.durationMinutes) : 25,
  );

  useEffect(() => {
    if (Number(timer?.durationMinutes) > 0) {
      setSelectedMinutes(Number(timer.durationMinutes));
    }
  }, [timer?.durationMinutes]);

  const state = timer?.state || 'idle';
  const running = state === 'running';
  const paused = state === 'paused';
  const completed = state === 'completed';
  const display = running || paused
    ? (timer?.remainingLabel || '00:00')
    : completed
      ? '00:00'
      : `${String(selectedMinutes).padStart(2, '0')}:00`;

  const primaryAction = () => {
    if (running) {
      callNative('pauseFocusSession');
    } else if (paused) {
      callNative('resumeFocusSession');
    } else {
      callNative('startFocusSession', selectedMinutes);
    }
  };

  return (
    <div className="screen-stack">
      <button className="back-link" type="button" onClick={() => onNavigate('focus')}>
        ‹  Focus
      </button>
      <div className="page-title">
        <p className="eyebrow">DIGITAL WELLBEING / TIMER</p>
        <h1>One thing at a time.</h1>
        <p>A simple focus block that keeps running while you use other apps.</p>
      </div>

      <Card className="focus-timer-card" padding={4}>
        <div className="timer-status-row">
          <Badge
            label={running ? 'In progress' : paused ? 'Paused' : completed ? 'Complete' : 'Ready'}
            variant={running ? 'success' : paused ? 'warning' : 'neutral'}
          />
          <span className="timer-caption">
            {running ? 'Stay with the task' : paused ? 'Your time is on hold' : completed ? 'Nice work' : 'Choose a duration'}
          </span>
        </div>
        <div className="timer-display" aria-live="polite">{display}</div>
        <div className="timer-progress-track">
          <div
            className="timer-progress"
            style={{
              width: running || paused
                ? `${Math.max(0, Math.min(100,
                    100 * (Number(timer?.remainingMillis || 0)
                    / Math.max(1, Number(timer?.durationMillis || 1)))))}%`
                : completed ? '100%' : '0%',
            }}
          />
        </div>

        <p className="eyebrow timer-preset-label">SESSION LENGTH</p>
        <div className="timer-presets">
          {presets.map(minutes => (
            <button
              key={minutes}
              type="button"
              className="timer-preset"
              data-selected={selectedMinutes === minutes ? 'true' : 'false'}
              disabled={running || paused}
              onClick={() => setSelectedMinutes(minutes)}
            >
              {minutes} min
            </button>
          ))}
        </div>
        <div className="timer-actions">
          <Button
            label={running ? 'Pause session' : paused ? 'Resume session' : completed ? 'Start another' : 'Start focus session'}
            variant="primary"
            size="lg"
            onClick={primaryAction}
          />
          {(running || paused) ? (
            <Button label="Finish early" variant="secondary" size="lg"
              onClick={() => callNative('finishFocusSession')} />
          ) : null}
        </div>
      </Card>

      <Card className="timer-note-card" padding={4}>
        <p className="eyebrow">WHAT THIS DOES</p>
        <p className="body-copy">
          Your timer is stored by Android and uses a system alarm to detect completion.
          It does not block apps or restrict what you can open during a session.
          Completion notifications depend on your Android notification settings.
        </p>
      </Card>
    </div>
  );
}

function FocusScheduleView({ schedule, onNavigate }) {
  const current = schedule || {};
  const [daysMask, setDaysMask] = useState(
    Number.isInteger(current.daysMask) && current.daysMask > 0 ? current.daysMask : 0b0011111,
  );
  const [startTime, setStartTime] = useState(
    `${String(current.hour ?? 9).padStart(2, '0')}:${String(current.minute ?? 0).padStart(2, '0')}`,
  );
  const [duration, setDuration] = useState(
    Number(current.durationMinutes) > 0 ? Number(current.durationMinutes) : 25,
  );
  const [message, setMessage] = useState('');
  const dayLabels = ['M', 'T', 'W', 'T', 'F', 'S', 'S'];
  const presets = [25, 45, 60, 90];

  useEffect(() => {
    if (!current) return;
    if (Number.isInteger(current.daysMask) && current.daysMask > 0) {
      setDaysMask(current.daysMask);
    }
    if (Number.isInteger(current.hour) && Number.isInteger(current.minute)) {
      setStartTime(`${String(current.hour).padStart(2, '0')}:${String(current.minute).padStart(2, '0')}`);
    }
    if (Number(current.durationMinutes) > 0) {
      setDuration(Number(current.durationMinutes));
    }
  }, [current.enabled, current.daysMask, current.hour, current.minute, current.durationMinutes]);

  const toggleDay = index => {
    setDaysMask(value => value ^ (1 << index));
    setMessage('');
  };

  const save = () => {
    if (daysMask <= 0 || !/^([01]\d|2[0-3]):[0-5]\d$/.test(startTime)) {
      setMessage('Choose at least one day and a valid local start time.');
      return;
    }
    const [hour, minute] = startTime.split(':').map(Number);
    if (callNative('saveFocusSchedule', daysMask, hour, minute, duration)) {
      setMessage('Saving your weekly routine…');
    } else {
      setMessage('Android bridge unavailable. Reopen Omepikya and try again.');
    }
  };

  return (
    <div className="screen-stack">
      <button className="back-link" type="button" onClick={() => onNavigate('focus')}>
        ‹  Focus
      </button>
      <div className="page-title">
        <p className="eyebrow">DIGITAL WELLBEING / SCHEDULE</p>
        <h1>Make focus a rhythm.</h1>
        <p>Choose when your weekly focus block should begin on this device.</p>
      </div>

      <Card className="schedule-status-card" padding={4}>
        <div className="section-heading compact">
          <div>
            <p className="eyebrow">WEEKLY ROUTINE</p>
            <h2>{current.enabled ? 'Schedule is on' : 'No schedule yet'}</h2>
          </div>
          <Badge label={current.enabled ? 'On' : 'Off'} variant={current.enabled ? 'success' : 'neutral'} />
        </div>
        {current.enabled ? (
          <>
            <p className="schedule-summary">{current.daysLabel} · {current.timeLabel}</p>
            <p className="focus-note">
              {current.durationMinutes}-minute session
              {current.nextTriggerLabel ? ` · Next: ${current.nextTriggerLabel}` : ''}
            </p>
            <Button label="Turn schedule off" variant="secondary" width="100%"
              onClick={() => {
                callNative('disableFocusSchedule');
                setMessage('Turning the weekly schedule off…');
              }} />
          </>
        ) : (
          <p className="body-copy">Your routine will repeat every selected week day until you turn it off.</p>
        )}
      </Card>

      <Card className="schedule-editor-card" padding={4}>
        <div className="section-block">
          <div>
            <p className="eyebrow">REPEAT ON</p>
            <h2 className="subsection-title">Choose your days</h2>
          </div>
          <div className="schedule-days">
            {dayLabels.map((label, index) => (
              <button
                key={`${label}-${index}`}
                type="button"
                className="schedule-day"
                data-selected={(daysMask & (1 << index)) !== 0 ? 'true' : 'false'}
                aria-pressed={(daysMask & (1 << index)) !== 0}
                aria-label={['Monday', 'Tuesday', 'Wednesday', 'Thursday', 'Friday', 'Saturday', 'Sunday'][index]}
                onClick={() => toggleDay(index)}
              >
                {label}
              </button>
            ))}
          </div>
        </div>

        <div className="schedule-field">
          <label htmlFor="focus-start-time">START TIME (PHONE LOCAL TIME)</label>
          <input
            id="focus-start-time"
            className="schedule-time-input"
            type="time"
            value={startTime}
            onChange={event => {
              setStartTime(event.target.value);
              setMessage('');
            }}
          />
        </div>

        <div className="section-block">
          <div>
            <p className="eyebrow">SESSION LENGTH</p>
            <h2 className="subsection-title">How long?</h2>
          </div>
          <div className="timer-presets">
            {presets.map(minutes => (
              <button
                key={minutes}
                type="button"
                className="timer-preset"
                data-selected={duration === minutes ? 'true' : 'false'}
                onClick={() => setDuration(minutes)}
              >
                {minutes} min
              </button>
            ))}
          </div>
        </div>

        {message ? <p className="schedule-feedback" role="status">{message}</p> : null}
        <Button label="Save weekly schedule" variant="primary" size="lg" width="100%" onClick={save} />
        <p className="focus-note">
          The routine uses your phone's local time. If a focus session is already running or paused,
          the scheduled occurrence is skipped instead of interrupting it.
        </p>
      </Card>
    </div>
  );
}

function TinyChatView({ nativeEvent }) {
  const [messages, setMessages] = useState([
    {
      id: 'welcome',
      role: 'assistant',
      text: "Hi, I'm Tiny. I can answer a few built-in prompts offline, or use your optional private HTTPS endpoint for cloud chat.",
    },
  ]);
  const [draft, setDraft] = useState('');
  const [busy, setBusy] = useState(false);
  const [status, setStatus] = useState('Checking Tiny status…');
  const [connected, setConnected] = useState(false);
  const [config, setConfig] = useState({ endpoint: '', cloudConfigured: false, tokenConfigured: false });
  const [settingsOpen, setSettingsOpen] = useState(false);
  const [endpoint, setEndpoint] = useState('');
  const [token, setToken] = useState('');
  const [settingsError, setSettingsError] = useState('');
  const sessionId = useRef(`tiny-${Date.now()}-${Math.random().toString(36).slice(2)}`);
  const requestId = useRef(0);
  const pendingId = useRef(null);
  const messageList = useRef(null);

  const readConfig = useCallback(() => {
    const bridge = native();
    if (!bridge || typeof bridge.getTinyConfig !== 'function') {
      setStatus('Native Tiny service unavailable');
      return;
    }
    try {
      const next = JSON.parse(bridge.getTinyConfig());
      setConfig(next);
      setEndpoint(next.endpoint || '');
      setStatus(next.status || 'Offline mode');
      setConnected(!!next.cloudConfigured);
    } catch {
      setStatus('Unable to read Tiny configuration');
    }
  }, []);

  useEffect(() => {
    readConfig();
  }, [readConfig]);

  useEffect(() => {
    if (!nativeEvent) return;
    if (nativeEvent.tinyDictation !== undefined) {
      setDraft(nativeEvent.tinyDictation || '');
    }
    if (nativeEvent.tinyDictationError) {
      setStatus(nativeEvent.tinyDictationError);
    }
    if (nativeEvent.tinyReply === undefined) return;
    const id = String(nativeEvent.tinyRequestId || '');
    if (pendingId.current && id !== pendingId.current) return;
    const replyId = `tiny-reply-${id}`;
    setMessages(current => {
      const exists = current.some(message => message.id === replyId);
      if (!exists) return [...current, { id: replyId, role: 'assistant', text: nativeEvent.tinyReply || 'No reply was returned.' }];
      return current.map(message => message.id === replyId
        ? { ...message, text: nativeEvent.tinyReply || 'No reply was returned.' }
        : message);
    });
    if (nativeEvent.tinySessionId) sessionId.current = nativeEvent.tinySessionId;
    setStatus(nativeEvent.tinyStatus || 'Tiny is ready');
    setConnected(!!nativeEvent.tinyConnected);
    setBusy(false);
    pendingId.current = null;
  }, [nativeEvent]);

  useEffect(() => {
    if (messageList.current) {
      messageList.current.scrollTo({
        top: messageList.current.scrollHeight,
        behavior: 'smooth',
      });
    }
  }, [messages]);

  const send = () => {
    const message = draft.trim();
    if (!message || busy) return;
    const id = String(++requestId.current);
    pendingId.current = id;
    setMessages(current => [
      ...current,
      { id: `tiny-user-${id}`, role: 'user', text: message },
      { id: `tiny-reply-${id}`, role: 'assistant', text: 'Tiny is thinking…', pending: true },
    ]);
    setDraft('');
    setBusy(true);
    if (!callNative('sendTinyMessage', message, sessionId.current, id)) {
      setMessages(current => current.map(item => item.id === `tiny-reply-${id}`
        ? { ...item, text: 'Tiny is unavailable because the Android bridge is not connected.', pending: false }
        : item));
      setStatus('Android bridge unavailable');
      setBusy(false);
      pendingId.current = null;
    }
  };

  const startNewChat = () => {
    if (busy) return;
    sessionId.current = `tiny-${Date.now()}-${Math.random().toString(36).slice(2)}`;
    pendingId.current = null;
    setMessages([{
      id: `welcome-${Date.now()}`,
      role: 'assistant',
      text: "A fresh conversation. What would you like to talk about?",
    }]);
    setStatus(config.cloudConfigured ? 'New cloud conversation ready' : 'New offline conversation ready');
  };

  const saveSettings = () => {
    const bridge = native();
    if (!bridge || typeof bridge.saveTinyConfig !== 'function') {
      setSettingsError('Android bridge unavailable.');
      return;
    }
    try {
      const result = JSON.parse(bridge.saveTinyConfig(endpoint, token));
      if (!result.ok) {
        setSettingsError(result.message || 'Could not save the endpoint.');
        return;
      }
      setSettingsError('');
      setToken('');
      setConfig(result.config || config);
      setStatus(result.message || 'Settings saved');
      setConnected(!!result.config?.cloudConfigured);
      setSettingsOpen(false);
    } catch {
      setSettingsError('Could not save Tiny settings.');
    }
  };

  return (
    <div className="tiny-chat-screen">
      <div className="tiny-chat-heading">
        <div className="tiny-avatar">t</div>
        <div className="tiny-heading-copy">
          <p className="eyebrow">OMEPIKYA ASSISTANT</p>
          <h1>Tiny</h1>
        </div>
        <div className="tiny-heading-actions">
          <Button label="New chat" variant="secondary" size="sm" isDisabled={busy} onClick={startNewChat} />
          <Button label="Settings" variant="ghost" size="sm" onClick={() => { setSettingsOpen(true); setSettingsError(''); }} />
        </div>
      </div>

      <div className="tiny-status">
        <span className="status-dot" data-ready={connected ? 'true' : 'false'} />
        <span>{status}</span>
        <Badge label={connected ? 'Cloud' : 'Offline'} variant={connected ? 'success' : 'neutral'} />
      </div>

      <div className="tiny-messages" ref={messageList} aria-live="polite">
        {messages.map(message => (
          <div className="tiny-message-row" data-role={message.role} key={message.id}>
            <div className="tiny-message-bubble" data-pending={message.pending ? 'true' : 'false'}>
              {message.text}
            </div>
          </div>
        ))}
      </div>

      <div className="tiny-composer">
        <TextInput
          label="Message Tiny"
          isLabelHidden
          value={draft}
          onChange={setDraft}
          placeholder="Ask Tiny something…"
          isDisabled={busy}
          onEnter={send}
          width="100%"
        />
        <Button label="Mic" variant="secondary" size="lg" isDisabled={busy}
          onClick={() => callNative('startTinyDictation')} />
        <Button label={busy ? 'Sending' : 'Send'} variant="primary" size="lg"
          isDisabled={!draft.trim() || busy} isLoading={busy} onClick={send} />
      </div>
      <p className="tiny-footnote">Offline mode supports a small set of built-in replies. Open-ended AI chat requires your configured cloud endpoint.</p>

      {settingsOpen ? (
        <div className="tiny-settings-backdrop" role="presentation" onClick={event => {
          if (event.target === event.currentTarget) setSettingsOpen(false);
        }}>
          <Card className="tiny-settings-panel" padding={4}>
            <div className="section-heading compact">
              <div>
                <p className="eyebrow">TINY CONNECTION</p>
                <h2>API settings</h2>
              </div>
              <Button label="Close" variant="ghost" size="sm" onClick={() => setSettingsOpen(false)} />
            </div>
            <p className="body-copy">
              Cloud mode is optional. Use a trusted HTTPS endpoint. Leave the URL blank to use local offline replies.
            </p>
            <TextInput label="API endpoint" value={endpoint} onChange={setEndpoint}
              placeholder="https://your-private-tiny-host.example" width="100%" />
            <TextInput label="API access token" type="password" value={token} onChange={setToken}
              placeholder={config.tokenConfigured ? 'Saved token · leave blank to keep' : 'Optional bearer token'}
              width="100%" />
            {settingsError ? <p className="tiny-settings-error">{settingsError}</p> : null}
            <Button label="Save connection" variant="primary" width="100%" onClick={saveSettings} />
            <p className="tiny-footnote">The saved token stays in Android app-private preferences; it is not returned to the React UI.</p>
          </Card>
        </div>
      ) : null}
    </div>
  );
}

function ActivityView({ onNavigate }) {
  return (
    <div className="screen-stack">
      <div className="page-title">
        <p className="eyebrow">YOUR ACTIVITY</p>
        <h1>Everything in one place.</h1>
        <p>Pick up where you left off.</p>
      </div>
      <div className="activity-list">
        <QuickAction symbol="↻" title="Command history" description="Your recent commands and results"
          onClick={() => onNavigate('history')} />
        <QuickAction symbol="◷" title="Automations" description="Scheduled actions and routines"
          onClick={() => onNavigate('automations')} />
        <QuickAction symbol="✧" title="Tiny assistant" description="Continue a conversation"
          onClick={() => onNavigate('tiny')} />
        <QuickAction symbol="?" title="Help & commands" description="Learn what Omepikya can do"
          onClick={() => onNavigate('help')} />
        <QuickAction symbol="⚙" title="Assistant preferences" description="Control proactive suggestions"
          onClick={() => onNavigate('proactiveSettings')} />
      </div>
    </div>
  );
}

function HistoryView({ data, onRefresh }) {
  const [query, setQuery] = useState('');
  const [confirmClear, setConfirmClear] = useState(false);
  const items = Array.isArray(data?.items) ? data.items : [];
  const filtered = items.filter(item => {
    const needle = query.trim().toLowerCase();
    if (!needle) return true;
    return [item.command, item.message, item.status].some(value =>
      String(value || '').toLowerCase().includes(needle));
  });

  return (
    <div className="screen-stack">
      <div className="page-title">
        <p className="eyebrow">COMMAND CENTER / HISTORY</p>
        <h1>Your command trail.</h1>
        <p>Review what Omepikya ran and how each task finished.</p>
      </div>

      <div className="history-metrics">
        <Card padding={3}>
          <span className="metric-label">RECORDED</span>
          <strong>{data?.total ?? 0}</strong>
        </Card>
        <Card padding={3}>
          <span className="metric-label">SUCCESSFUL</span>
          <strong>{data?.successful ?? 0}</strong>
        </Card>
        <Card padding={3}>
          <span className="metric-label">FAILED</span>
          <strong>{data?.failed ?? 0}</strong>
        </Card>
      </div>

      <div className="history-toolbar">
        <input
          className="history-search"
          type="search"
          value={query}
          onChange={event => setQuery(event.target.value)}
          placeholder="Search commands or results…"
          aria-label="Search command history"
        />
        <Button label="Refresh" variant="ghost" size="sm" onClick={onRefresh} />
      </div>

      {filtered.length ? (
        <div className="history-list">
          {filtered.map((item, index) => (
            <Card className="history-item" padding={3} key={item.id || `${item.timestamp}-${index}`}>
              <div className="history-item-top">
                <Badge
                  label={item.success ? 'Success' : (item.status || 'Failed')}
                  variant={item.success ? 'success' : 'error'}
                />
                <span className="history-time">{item.timeLabel || ''}</span>
              </div>
              <strong className="history-command">{item.command || 'Unnamed command'}</strong>
              {item.message ? <p className="history-message">{item.message}</p> : null}
              <div className="history-meta">
                <span>{item.attemptCount || 0} attempts</span>
                {item.id ? <span>{item.id.slice(0, 8)}</span> : null}
              </div>
            </Card>
          ))}
        </div>
      ) : (
        <Card padding={4}>
          <p className="body-copy">{query ? 'No commands match this search.' : (data?.message || 'Your command history is empty.')}</p>
        </Card>
      )}

      <div className="history-footer">
        {confirmClear ? (
          <div className="clear-confirm">
            <p>Clear all saved command history from this device?</p>
            <Button label="Keep history" variant="secondary" size="sm" onClick={() => setConfirmClear(false)} />
            <Button label="Clear history" variant="destructive" size="sm"
              onClick={() => {
                setConfirmClear(false);
                callNative('clearCommandHistory');
                window.setTimeout(onRefresh, 350);
              }} />
          </div>
        ) : (
          <Button label="Clear saved history" variant="ghost" size="sm"
            isDisabled={!items.length}
            onClick={() => setConfirmClear(true)} />
        )}
      </div>
    </div>
  );
}

function localDateTimeValue(offsetMinutes = 30) {
  const date = new Date(Date.now() + offsetMinutes * 60000);
  date.setSeconds(0, 0);
  return new Date(date.getTime() - date.getTimezoneOffset() * 60000)
    .toISOString()
    .slice(0, 16);
}

function AutomationsView({ data, onRefresh }) {
  const [name, setName] = useState('');
  const [command, setCommand] = useState('');
  const [triggerAt, setTriggerAt] = useState(() => localDateTimeValue(30));
  const [message, setMessage] = useState('');
  const [cancelId, setCancelId] = useState('');
  const items = Array.isArray(data?.items) ? data.items : [];

  const schedule = event => {
    event.preventDefault();
    const triggerTime = new Date(triggerAt).getTime();
    if (!command.trim()) {
      setMessage('Add the command you want Omepikya to run.');
      return;
    }
    if (!Number.isFinite(triggerTime) || triggerTime <= Date.now()) {
      setMessage('Choose a future date and time.');
      return;
    }
    if (callNative('createAutomation', name.trim(), command.trim(), triggerTime)) {
      setMessage('Scheduling your automation…');
      setName('');
      setCommand('');
      setTriggerAt(localDateTimeValue(30));
    } else {
      setMessage('Android bridge unavailable. Reopen Omepikya and try again.');
    }
  };

  return (
    <div className="screen-stack">
      <div className="page-title">
        <p className="eyebrow">COMMAND CENTER / AUTOMATIONS</p>
        <h1>Let routine run itself.</h1>
        <p>Schedule a command for a future time. You can review or cancel it before it runs.</p>
      </div>

      <Card className="automation-create-card" padding={4}>
        <p className="eyebrow">NEW AUTOMATION</p>
        <form className="automation-form" onSubmit={schedule}>
          <label htmlFor="automation-name">NAME (OPTIONAL)</label>
          <input id="automation-name" className="automation-input" value={name}
            onChange={event => setName(event.target.value)} placeholder="e.g. Morning routine" maxLength={80} />
          <label htmlFor="automation-command">COMMAND</label>
          <textarea id="automation-command" className="automation-input automation-command-input"
            value={command} onChange={event => setCommand(event.target.value)}
            placeholder="What should Omepikya do?" maxLength={2000} rows={3} required />
          <label htmlFor="automation-time">RUN AT (YOUR DEVICE'S LOCAL TIME)</label>
          <input id="automation-time" className="automation-input" type="datetime-local"
            min={localDateTimeValue(1)} value={triggerAt}
            onChange={event => setTriggerAt(event.target.value)} required />
          {message ? <p className="automation-feedback" role="status">{message}</p> : null}
          <Button label="Schedule command" variant="primary" size="lg" width="100%" type="submit" />
        </form>
        <p className="focus-note">
          Scheduled commands go through Omepikya's existing command and safety checks when they run.
          Android may deliver alarms later when exact-alarm access is unavailable.
        </p>
      </Card>

      <section className="section-block">
        <div className="section-heading">
          <div>
            <p className="eyebrow">SCHEDULED TASKS</p>
            <h2>Your automations</h2>
          </div>
          <Badge label={`${data?.active ?? 0} active`} variant={Number(data?.active) ? 'info' : 'neutral'} />
        </div>
        <div className="automation-toolbar">
          <p className="body-copy">{data?.message || 'Loading scheduled tasks…'}</p>
          <Button label="Refresh" size="sm" variant="ghost" onClick={onRefresh} />
        </div>
        {items.length ? (
          <div className="automation-list">
            {items.map(item => (
              <Card className="automation-item" padding={3} key={item.id}>
                <div className="automation-item-top">
                  <Badge label={item.status || 'Pending'}
                    variant={item.status === 'SUCCESS' ? 'success' : item.status === 'FAILED' ? 'error' : item.enabled ? 'info' : 'neutral'} />
                  <span className="history-time">{item.triggerLabel}</span>
                </div>
                <strong className="automation-name">{item.name || 'Omepikya automation'}</strong>
                <p className="automation-command">{item.command}</p>
                {item.lastError ? <p className="automation-error">{item.lastError}</p> : null}
                {item.canCancel ? (
                  cancelId === item.id ? (
                    <div className="automation-cancel-confirm">
                      <span>Cancel this scheduled command?</span>
                      <Button label="Keep" size="sm" variant="ghost" onClick={() => setCancelId('')} />
                      <Button label="Cancel task" size="sm" variant="destructive"
                        onClick={() => {
                          setCancelId('');
                          callNative('cancelAutomation', item.id);
                          setMessage('Cancelling automation…');
                        }} />
                    </div>
                  ) : (
                    <Button label="Cancel automation" size="sm" variant="secondary"
                      onClick={() => setCancelId(item.id)} />
                  )
                ) : null}
              </Card>
            ))}
          </div>
        ) : (
          <Card padding={4}>
            <p className="body-copy">No scheduled automations yet. Create one above to get started.</p>
          </Card>
        )}
      </section>
    </div>
  );
}

const helpTopics = [
  {
    title: 'Control your phone',
    description: 'Use plain language to ask Omepikya to open apps or change supported system settings.',
    examples: ['Open YouTube', 'Open Android Settings', 'Turn on Wi-Fi', 'Set volume to 30 percent'],
  },
  {
    title: 'Plan before acting',
    description: 'Use Plan to review a task before running it. Sensitive actions can still require an explicit confirmation.',
    examples: ['Plan a message to Alex', 'Plan my commute home'],
  },
  {
    title: 'Digital wellbeing',
    description: 'Screen Time reads Android usage data after you enable Usage Access. Focus profiles use Android Do Not Disturb access.',
    examples: ['Open Screen Time', 'Set Work focus mode', 'Start a 25 minute focus session'],
  },
  {
    title: 'Automations',
    description: 'Schedule a command for a future time. Android may defer alarms when exact-alarm access is unavailable.',
    examples: ['Schedule a reminder for tomorrow morning', 'Open Settings at 8 PM'],
  },
];

const proactiveOptions = [
  {
    key: 'enabled',
    title: 'Proactive suggestions',
    description: 'Allow Omepikya to surface useful actions without waiting for a command.',
  },
  {
    key: 'behavior',
    title: 'Behavior suggestions',
    description: 'Use repeated command patterns to make more relevant suggestions.',
  },
  {
    key: 'context',
    title: 'Context suggestions',
    description: 'Use recent commands and current context when suggesting an action.',
  },
  {
    key: 'automation',
    title: 'Automation suggestions',
    description: 'Remind you about upcoming scheduled tasks.',
  },
  {
    key: 'confirmSensitive',
    title: 'Confirm sensitive actions',
    description: 'Keep an explicit confirmation step before sensitive actions.',
  },
];

function ProactiveSettingsView({ settings, onNavigate, onReset }) {
  const defaults = {
    enabled: true,
    behavior: true,
    context: true,
    automation: true,
    confirmSensitive: true,
  };
  const [values, setValues] = useState({ ...defaults, ...(settings || {}) });
  const [message, setMessage] = useState('');

  useEffect(() => {
    setValues(current => ({ ...current, ...(settings || {}) }));
  }, [
    settings?.enabled,
    settings?.behavior,
    settings?.context,
    settings?.automation,
    settings?.confirmSensitive,
  ]);

  const change = (key, value) => {
    setValues(current => ({ ...current, [key]: value }));
    setMessage('Saving preference…');
    if (!callNative('setProactiveSetting', key, value)) {
      setMessage('Android settings bridge unavailable.');
    }
  };

  return (
    <div className="screen-stack">
      <button className="back-link" type="button" onClick={() => onNavigate('activity')}>
        ‹  Activity
      </button>
      <div className="page-title">
        <p className="eyebrow">OMEPIKYA / PREFERENCES</p>
        <h1>Helpful, on your terms.</h1>
        <p>Choose when Omepikya can offer suggestions and how it handles sensitive actions.</p>
      </div>

      <Card className="proactive-overview" padding={4}>
        <div className="section-heading compact">
          <div>
            <p className="eyebrow">PROACTIVE INTELLIGENCE</p>
            <h2>{values.enabled ? 'Suggestions are enabled' : 'Suggestions are paused'}</h2>
          </div>
          <Badge label={values.enabled ? 'On' : 'Off'} variant={values.enabled ? 'success' : 'neutral'} />
        </div>
        <p className="body-copy">
          Omepikya can surface relevant ideas based on your selected preferences.
          Suggestions never authorize or execute sensitive actions by themselves.
        </p>
      </Card>

      <section className="section-block">
        <div className="section-heading">
          <div>
            <p className="eyebrow">SUGGESTION CONTROLS</p>
            <h2>What should Omepikya use?</h2>
          </div>
        </div>
        <div className="proactive-settings-list">
          {proactiveOptions.map(option => (
            <div className="proactive-setting-row" key={option.key}>
              <Switch
                label={option.title}
                description={option.description}
                value={!!values[option.key]}
                isDisabled={option.key !== 'enabled' && !values.enabled}
                onChange={next => change(option.key, next)}
              />
            </div>
          ))}
        </div>
      </section>

      {message ? <p className="schedule-feedback" role="status">{message}</p> : null}
      <Card className="proactive-security-note" padding={4}>
        <p className="eyebrow">SAFETY</p>
        <p className="body-copy">
          Sensitive actions continue to follow the native command safety and confirmation pipeline.
          Turning off suggestions does not disable commands; disabling confirmation changes only the
          preference used by that pipeline.
        </p>
      </Card>
      <Button label="Reset preferences to defaults" variant="secondary" width="100%"
        onClick={() => {
          setValues(defaults);
          setMessage('Restoring defaults…');
          callNative('resetProactiveSettings');
          onReset();
        }} />
    </div>
  );
}

function HelpView({ onNavigate, setCommand }) {
  return (
    <div className="screen-stack">
      <div className="page-title">
        <p className="eyebrow">OMEPIKYA / GUIDE</p>
        <h1>How can we help?</h1>
        <p>Explore what Omepikya can do and how its Android permissions work.</p>
      </div>
      {helpTopics.map((topic, index) => (
        <Card className="help-topic" padding={4} key={topic.title}>
          <p className="eyebrow">0{index + 1} / GUIDE</p>
          <h2>{topic.title}</h2>
          <p className="body-copy">{topic.description}</p>
          <div className="help-examples">
            {topic.examples.map(example => (
              <button key={example} type="button" className="help-example"
                onClick={() => {
                  setCommand(example);
                  onNavigate('command');
                }}>
                <span>{example}</span><span aria-hidden="true">↗</span>
              </button>
            ))}
          </div>
        </Card>
      ))}
      <div className="focus-note">
        Usage Access and Do Not Disturb access are granted by you in Android Settings. Omepikya does not silently enable them.
      </div>
    </div>
  );
}

function LauncherHomeView() {
  const [snapshot, setSnapshot] = useState({ apps: [], appCount: 0, defaultHome: false, loaded: false });
  const [query, setQuery] = useState('');
  const [now, setNow] = useState(() => new Date());
  const [connection, setConnection] = useState('Connecting to Android');

  const readLauncherSnapshot = useCallback(() => {
    const bridge = window.OmepikyaLauncherAndroid;
    if (!bridge || typeof bridge.getSnapshot !== 'function') {
      setConnection('Launcher bridge unavailable');
      return;
    }
    try {
      const next = JSON.parse(bridge.getSnapshot());
      setSnapshot(current => ({ ...current, ...next }));
      setConnection('Connected');
    } catch {
      setConnection('Waiting for Android');
    }
  }, []);

  useEffect(() => {
    readLauncherSnapshot();
    const timer = window.setInterval(readLauncherSnapshot, 5000);
    window.omepikyaLauncherUi = {
      handleLauncherEvent: next => {
        try {
          const parsed = typeof next === 'string' ? JSON.parse(next) : next;
          setSnapshot(current => ({ ...current, ...parsed }));
        } catch {
          readLauncherSnapshot();
        }
      },
    };
    const clockTimer = window.setInterval(() => setNow(new Date()), 15000);
    return () => {
      window.clearInterval(timer);
      window.clearInterval(clockTimer);
      delete window.omepikyaLauncherUi;
    };
  }, [readLauncherSnapshot]);

  const apps = Array.isArray(snapshot.apps) ? snapshot.apps : [];
  const needle = query.trim().toLocaleLowerCase();
  const filteredApps = apps.filter(app =>
    String(app.name || '').toLocaleLowerCase().includes(needle)
      || String(app.packageName || '').toLocaleLowerCase().includes(needle)
  );
  const hour = now.getHours();
  const greeting = hour < 12 ? 'Good morning.' : hour < 17 ? 'Good afternoon.' : 'Good evening.';
  const time = new Intl.DateTimeFormat(undefined, {
    hour: 'numeric',
    minute: '2-digit',
  }).format(now);
  const date = new Intl.DateTimeFormat(undefined, {
    weekday: 'long',
    day: 'numeric',
    month: 'long',
  }).format(now);

  const launch = packageName => {
    const bridge = window.OmepikyaLauncherAndroid;
    if (bridge && typeof bridge.launchApp === 'function') {
      bridge.launchApp(packageName);
    } else {
      setConnection('Launcher bridge unavailable');
    }
  };

  const openInfo = packageName => {
    const bridge = window.OmepikyaLauncherAndroid;
    if (bridge && typeof bridge.openAppInfo === 'function') {
      bridge.openAppInfo(packageName);
    }
  };

  const openNative = method => {
    const bridge = window.OmepikyaLauncherAndroid;
    if (bridge && typeof bridge[method] === 'function') bridge[method]();
  };

  return (
    <div className="launcher-app">
      <header className="launcher-header">
        <button className="launcher-brand" type="button" aria-label="Refresh app list"
          onClick={readLauncherSnapshot}>
          <span className="launcher-brand-symbol">✳</span>
          <span>OMEPIKYA</span>
        </button>
        <div className="launcher-header-actions">
          <span className="launcher-connection" data-connected={connection === 'Connected'} title={connection} />
          <button className="launcher-settings" type="button" aria-label="Phone settings"
            onClick={() => openNative('openPhoneSettings')}>⚙</button>
        </div>
      </header>

      <main className="launcher-main">
        <section className="launcher-greeting">
          <p className="launcher-date">{date}</p>
          <h1>{greeting}</h1>
          <p className="launcher-subtitle">Make room for what matters.</p>
          <div className="launcher-clock" aria-label={time}>{time}</div>
        </section>

        <section className="launcher-controls">
          <div className="launcher-home-status">
            <div className="launcher-home-status-copy">
              <span className="launcher-overline">YOUR HOME SCREEN</span>
              <strong>{snapshot.defaultHome ? 'Omepikya is your default home.' : 'Make Omepikya your home.'}</strong>
            </div>
            <Badge label={snapshot.defaultHome ? 'Default' : 'Optional'} variant={snapshot.defaultHome ? 'success' : 'neutral'} />
          </div>
          {!snapshot.defaultHome ? (
            <Button label="Set as default home" variant="secondary" width="100%"
              onClick={() => openNative('requestHomeRole')} />
          ) : null}
          <div className="launcher-shortcuts">
            <button type="button" onClick={() => openNative('openCommandCenter')}>
              <span aria-hidden="true">⌘</span><strong>Command Center</strong>
            </button>
            <button type="button" onClick={() => openNative('openScreenTime')}>
              <span aria-hidden="true">◷</span><strong>Screen time</strong>
            </button>
            <button type="button" onClick={() => openNative('openFocusModes')}>
              <span aria-hidden="true">◐</span><strong>Focus</strong>
            </button>
          </div>
        </section>

        <section className="launcher-apps-section">
          <div className="launcher-apps-heading">
            <div>
              <span className="launcher-overline">YOUR APPS</span>
              <h2>Everything you need.</h2>
            </div>
            <span className="launcher-app-count">
              {filteredApps.length}{query ? ` / ${apps.length}` : ''}
            </span>
          </div>

          <label className="launcher-search">
            <span aria-hidden="true">⌕</span>
            <input
              type="search"
              value={query}
              onChange={event => setQuery(event.target.value)}
              placeholder="Search apps"
              aria-label="Search installed apps"
            />
            {query ? (
              <button type="button" aria-label="Clear search" onClick={() => setQuery('')}>×</button>
            ) : null}
          </label>

          {snapshot.loadFailed ? (
            <div className="launcher-empty">
              Android couldn't load your apps. Check app access and try reopening the launcher.
            </div>
          ) : filteredApps.length ? (
            <div className="launcher-app-list">
              {filteredApps.map(app => (
                <div className="launcher-app-item" key={app.packageName}>
                  <button className="launcher-app-name" type="button"
                    onClick={() => launch(app.packageName)}
                    onContextMenu={event => {
                      event.preventDefault();
                      openInfo(app.packageName);
                    }}
                    aria-label={`Open ${app.name}. Long press or use App Info for settings.`}>
                    {app.name}
                  </button>
                  <button className="launcher-app-info" type="button"
                    onClick={() => openInfo(app.packageName)}
                    aria-label={`App info for ${app.name}`}>
                    INFO
                  </button>
                </div>
              ))}
            </div>
          ) : (
            <div className="launcher-empty">
              {snapshot.loaded
                ? (query ? 'No apps match your search.' : 'No launchable apps were found.')
                : 'Loading your apps…'}
            </div>
          )}
          <p className="launcher-apps-note">
            Tap an app to open it. Hold an app name or use INFO for Android app settings.
          </p>
        </section>
      </main>
      <footer className="launcher-footer">
        <span>OMEPIKYA</span><span>QUIET BY DESIGN</span>
      </footer>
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
    return ['launcher', 'home', 'command', 'screenTime', 'focus', 'focusTimer', 'focusSchedule', 'history', 'automations', 'help', 'proactiveSettings', 'tiny', 'activity'].includes(requested)
      ? requested
      : 'home';
  });
  const [command, setCommand] = useState('');
  const [snapshot, setSnapshot] = useState(emptySnapshot);
  const [screenTime, setScreenTime] = useState({ hasAccess: false, totalLabel: 'Loading…', week: [], apps: [] });
  const [historyData, setHistoryData] = useState({ items: [], total: 0, successful: 0, failed: 0, message: 'Loading command history…' });
  const [automationData, setAutomationData] = useState({ items: [], total: 0, active: 0, message: 'Loading scheduled tasks…' });
  const [nativeEvent, setNativeEvent] = useState(null);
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
          if (parsed && (parsed.tinyReply !== undefined
              || parsed.tinyDictation !== undefined
              || parsed.tinyDictationError !== undefined)) {
            setNativeEvent(parsed);
          }
        } catch {
          readSnapshot();
        }
      },
      navigateTo: screen => {
        const allowed = [
          'home', 'command', 'screenTime', 'focus', 'focusTimer',
          'focusSchedule', 'history', 'automations', 'help',
          'proactiveSettings', 'tiny', 'activity',
        ];
        if (allowed.includes(screen)) setView(screen);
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

  const readHistory = useCallback(() => {
    const bridge = native();
    if (!bridge || typeof bridge.getHistorySnapshot !== 'function') return;
    try {
      setHistoryData(JSON.parse(bridge.getHistorySnapshot()));
    } catch {
      setHistoryData(current => ({ ...current, message: 'Unable to read command history.' }));
    }
  }, []);

  useEffect(() => {
    if (view !== 'history') return undefined;
    readHistory();
    const timer = window.setInterval(readHistory, 5000);
    return () => window.clearInterval(timer);
  }, [view, readHistory]);

  const readAutomations = useCallback(() => {
    const bridge = native();
    if (!bridge || typeof bridge.getAutomationSnapshot !== 'function') return;
    try {
      setAutomationData(JSON.parse(bridge.getAutomationSnapshot()));
    } catch {
      setAutomationData(current => ({ ...current, message: 'Unable to read scheduled automations.' }));
    }
  }, []);

  useEffect(() => {
    if (view !== 'automations') return undefined;
    readAutomations();
    const timer = window.setInterval(readAutomations, 4000);
    return () => window.clearInterval(timer);
  }, [view, readAutomations]);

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
      {view === 'launcher' ? <LauncherHomeView /> : (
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
              onExecute={runCommand} onPlan={planCommand} onVoice={startVoice} onNavigate={setView} />
          ) : null}
          {view === 'screenTime' ? <ScreenTimeView data={screenTime} onRefresh={readScreenTime} /> : null}
          {view === 'focus' ? <FocusView focus={snapshot.focus} onNavigate={setView} /> : null}
          {view === 'focusTimer' ? <FocusTimerView timer={snapshot.focusTools?.timer} onNavigate={setView} /> : null}
          {view === 'focusSchedule' ? <FocusScheduleView schedule={snapshot.focusTools?.schedule} onNavigate={setView} /> : null}
          {view === 'history' ? <HistoryView data={historyData} onRefresh={readHistory} /> : null}
          {view === 'automations' ? <AutomationsView data={automationData} onRefresh={readAutomations} /> : null}
          {view === 'help' ? <HelpView onNavigate={setView} setCommand={setCommand} /> : null}
          {view === 'proactiveSettings' ? <ProactiveSettingsView settings={snapshot.proactiveSettings} onNavigate={setView} onReset={readSnapshot} /> : null}
          {view === 'tiny' ? <TinyChatView nativeEvent={nativeEvent} /> : null}
          {view === 'activity' ? <ActivityView onNavigate={setView} /> : null}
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
      )}
    </Theme>
  );
}
