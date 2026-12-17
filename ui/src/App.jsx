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
          <span className="section-count">02</span>
        </div>
        <div className="quick-grid">
          <QuickAction
            symbol="◷"
            title="Screen time"
            description="Usage today and this week"
            onClick={() => callNative('openScreenTime')}
          />
          <QuickAction
            symbol="◐"
            title="Focus modes"
            description="Quiet time, sleep and work"
            onClick={() => callNative('openFocusModes')}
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

function FocusView() {
  return (
    <div className="screen-stack">
      <div className="page-title">
        <p className="eyebrow">DIGITAL WELLBEING</p>
        <h1>Make room to focus.</h1>
        <p>Reduce interruptions and give your attention a little structure.</p>
      </div>
      <Card className="focus-feature" padding={4}>
        <div className="focus-orb">◐</div>
        <p className="eyebrow">PHONE-LEVEL CONTROLS</p>
        <h2>Choose a focus mode</h2>
        <p className="body-copy">Do Not Disturb, Sleep, Reduce Interruptions, Personal Time and Work. Android asks you to grant notification-policy access before Omepikya can change these settings.</p>
        <Button label="Open focus modes" variant="primary" width="100%"
          onClick={() => callNative('openFocusModes')} />
      </Card>
      <div className="quick-grid">
        <QuickAction symbol="◷" title="Focus timer" description="25, 45, 60 or 90 minutes"
          onClick={() => callNative('openFocusTimer')} />
        <QuickAction symbol="▦" title="Weekly schedule" description="Repeat on selected days"
          onClick={() => callNative('openFocusSchedule')} />
      </div>
      <div className="focus-note">
        Focus modes control Android's interruption filter. Focus timers do not block apps.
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
  { id: 'focus', label: 'Focus', symbol: '◐' },
  { id: 'activity', label: 'Activity', symbol: '◷' },
];

export default function App() {
  const [view, setView] = useState('home');
  const [command, setCommand] = useState('');
  const [snapshot, setSnapshot] = useState(emptySnapshot);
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
          {view === 'focus' ? <FocusView /> : null}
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
