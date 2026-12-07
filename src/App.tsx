import { useEffect, useMemo, useState } from 'react'
import {
  Bell, BellOff, BellRing, Check, Clock, Pencil, Plus, Repeat, Trash2, X, RotateCcw,
} from 'lucide-react'
import './App.css'
import Deck, { type DeckItem, type Tone } from './Deck'

type RepeatKind = 'none' | 'daily' | 'weekly' | 'monthly'

interface Reminder {
  id: string
  title: string
  notes: string
  due: number | null // timestamp em ms; null = sem data
  repeat: RepeatKind
  done: boolean
  notified: boolean
  createdAt: number
}

const STORAGE_KEY = 'lembretes:v1'

const REPEAT_LABEL: Record<RepeatKind, string> = {
  none: 'Não repete',
  daily: 'Todo dia',
  weekly: 'Toda semana',
  monthly: 'Todo mês',
}

function load(): Reminder[] {
  try {
    const raw = localStorage.getItem(STORAGE_KEY)
    return raw ? (JSON.parse(raw) as Reminder[]) : []
  } catch {
    return []
  }
}

function nextOccurrence(due: number, repeat: RepeatKind): number {
  const d = new Date(due)
  const now = Date.now()
  do {
    if (repeat === 'daily') d.setDate(d.getDate() + 1)
    else if (repeat === 'weekly') d.setDate(d.getDate() + 7)
    else if (repeat === 'monthly') d.setMonth(d.getMonth() + 1)
    else break
  } while (d.getTime() <= now)
  return d.getTime()
}

// <input type="datetime-local"> trabalha com horário local, sem fuso
function toInputValue(ts: number | null): string {
  if (ts == null) return ''
  const d = new Date(ts)
  const pad = (n: number) => String(n).padStart(2, '0')
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}T${pad(d.getHours())}:${pad(d.getMinutes())}`
}

function startOfDay(ts: number): number {
  const d = new Date(ts)
  d.setHours(0, 0, 0, 0)
  return d.getTime()
}

function formatDue(ts: number, now: number): string {
  const time = new Date(ts).toLocaleTimeString('pt-BR', { hour: '2-digit', minute: '2-digit' })
  const dayDiff = Math.round((startOfDay(ts) - startOfDay(now)) / 86_400_000)
  if (dayDiff === 0) return `Hoje, ${time}`
  if (dayDiff === 1) return `Amanhã, ${time}`
  if (dayDiff === -1) return `Ontem, ${time}`
  const date = new Date(ts).toLocaleDateString('pt-BR', {
    weekday: 'short', day: '2-digit', month: 'short',
  })
  return `${date}, ${time}`
}

function quickTimes(now: number) {
  const inOneHour = new Date(now + 60 * 60 * 1000)
  inOneHour.setSeconds(0, 0)
  const tonight = new Date(now)
  tonight.setHours(19, 0, 0, 0)
  const tomorrowMorning = new Date(now)
  tomorrowMorning.setDate(tomorrowMorning.getDate() + 1)
  tomorrowMorning.setHours(9, 0, 0, 0)
  const options = [
    { label: 'Em 1 hora', ts: inOneHour.getTime() },
    { label: 'Amanhã 9h', ts: tomorrowMorning.getTime() },
  ]
  if (tonight.getTime() > now) options.splice(1, 0, { label: 'Hoje 19h', ts: tonight.getTime() })
  return options
}

function notify(r: Reminder) {
  if (!('Notification' in window) || Notification.permission !== 'granted') return
  try {
    new Notification('⏰ ' + r.title, { body: r.notes || 'Hora do seu lembrete!', tag: r.id })
  } catch {
    // alguns navegadores de celular só permitem notificações via service worker
  }
}

function beep() {
  try {
    const ctx = new AudioContext()
    const osc = ctx.createOscillator()
    const gain = ctx.createGain()
    osc.frequency.value = 880
    gain.gain.setValueAtTime(0.2, ctx.currentTime)
    gain.gain.exponentialRampToValueAtTime(0.001, ctx.currentTime + 0.6)
    osc.connect(gain).connect(ctx.destination)
    osc.start()
    osc.stop(ctx.currentTime + 0.6)
  } catch {
    /* sem áudio, tudo bem */
  }
}

interface FormState {
  id: string | null
  title: string
  notes: string
  due: string
  repeat: RepeatKind
}

const emptyForm: FormState = { id: null, title: '', notes: '', due: '', repeat: 'none' }

export default function App() {
  const [reminders, setReminders] = useState<Reminder[]>(load)
  const [now, setNow] = useState(() => Date.now())
  const [form, setForm] = useState<FormState | null>(null)
  const [alerts, setAlerts] = useState<Reminder[]>([])
  const [showDone, setShowDone] = useState(false)
  const [toast, setToast] = useState<{ text: string; undo: Reminder[] } | null>(null)
  const [permission, setPermission] = useState<NotificationPermission | 'unsupported'>(
    'Notification' in window ? Notification.permission : 'unsupported',
  )

  useEffect(() => {
    localStorage.setItem(STORAGE_KEY, JSON.stringify(reminders))
  }, [reminders])

  // relógio: atualiza a cada 15s e dispara os lembretes que venceram
  useEffect(() => {
    const id = setInterval(() => setNow(Date.now()), 15_000)
    return () => clearInterval(id)
  }, [])

  useEffect(() => {
    const due = reminders.filter((r) => !r.done && !r.notified && r.due != null && r.due <= now)
    if (due.length === 0) return
    due.forEach(notify)
    beep()
    setAlerts((a) => [...a, ...due.filter((d) => !a.some((x) => x.id === d.id))])
    setReminders((rs) => rs.map((r) => (due.some((d) => d.id === r.id) ? { ...r, notified: true } : r)))
  }, [now, reminders])

  const groups = useMemo(() => {
    const today = startOfDay(now)
    const tomorrow = today + 86_400_000
    const pending = reminders.filter((r) => !r.done)
    const byDue = (a: Reminder, b: Reminder) => (a.due ?? 0) - (b.due ?? 0)
    return {
      overdue: pending.filter((r) => r.due != null && r.due < now).sort(byDue),
      today: pending.filter((r) => r.due != null && r.due >= now && r.due < tomorrow).sort(byDue),
      upcoming: pending.filter((r) => r.due != null && r.due >= tomorrow).sort(byDue),
      noDate: pending.filter((r) => r.due == null).sort((a, b) => b.createdAt - a.createdAt),
      done: reminders.filter((r) => r.done).sort((a, b) => b.createdAt - a.createdAt),
    }
  }, [reminders, now])

  useEffect(() => {
    if (!toast) return
    const id = setTimeout(() => setToast(null), 5000)
    return () => clearTimeout(id)
  }, [toast])

  // ordem da pilha: os mais distantes ficam no fundo, o mais urgente fica por cima (último)
  const deckItems: DeckItem[] = useMemo(() => {
    const tag = (rs: Reminder[], tone: Tone) =>
      rs.map((r) => ({
        id: r.id,
        title: r.title,
        notes: r.notes,
        when: r.due != null ? formatDue(r.due, now) : null,
        repeatLabel: r.repeat !== 'none' ? REPEAT_LABEL[r.repeat] : null,
        tone,
      }))
    return [
      ...tag(groups.noDate, 'nodate'),
      ...tag([...groups.upcoming].reverse(), 'upcoming'),
      ...tag([...groups.today].reverse(), 'today'),
      ...tag([...groups.overdue].reverse(), 'overdue'),
    ]
  }, [groups, now])

  function withUndo(text: string, change: () => void) {
    setToast({ text, undo: reminders })
    change()
  }

  const pendingCount = reminders.filter((r) => !r.done).length

  async function askPermission() {
    if (!('Notification' in window)) return
    setPermission(await Notification.requestPermission())
  }

  function save(e: React.FormEvent) {
    e.preventDefault()
    if (!form || !form.title.trim()) return
    const due = form.due ? new Date(form.due).getTime() : null
    const repeat = due == null ? 'none' : form.repeat
    if (form.id) {
      setReminders((rs) =>
        rs.map((r) =>
          r.id === form.id
            ? { ...r, title: form.title.trim(), notes: form.notes.trim(), due, repeat, notified: due != null && due <= Date.now() && r.notified }
            : r,
        ),
      )
    } else {
      setReminders((rs) => [
        ...rs,
        {
          id: crypto.randomUUID(),
          title: form.title.trim(),
          notes: form.notes.trim(),
          due,
          repeat,
          done: false,
          notified: false,
          createdAt: Date.now(),
        },
      ])
      if (due != null && permission === 'default') void askPermission()
    }
    setForm(null)
  }

  function complete(id: string) {
    setReminders((rs) =>
      rs.map((r) => {
        if (r.id !== id) return r
        if (r.repeat !== 'none' && r.due != null) {
          return { ...r, due: nextOccurrence(r.due, r.repeat), notified: false }
        }
        return { ...r, done: true }
      }),
    )
    setAlerts((a) => a.filter((x) => x.id !== id))
  }

  function snooze(id: string, minutes: number) {
    const due = Date.now() + minutes * 60_000
    setReminders((rs) => rs.map((r) => (r.id === id ? { ...r, due, notified: false } : r)))
    setAlerts((a) => a.filter((x) => x.id !== id))
  }

  function reopen(id: string) {
    setReminders((rs) => rs.map((r) => (r.id === id ? { ...r, done: false, notified: true } : r)))
  }

  function remove(id: string) {
    setReminders((rs) => rs.filter((r) => r.id !== id))
    setAlerts((a) => a.filter((x) => x.id !== id))
  }

  function edit(r: Reminder) {
    setForm({ id: r.id, title: r.title, notes: r.notes, due: toInputValue(r.due), repeat: r.repeat })
  }

  function clearDone() {
    setReminders((rs) => rs.filter((r) => !r.done))
  }

  const renderItem = (r: Reminder, overdue = false) => (
    <li key={r.id} className={`item${r.done ? ' done' : ''}${overdue ? ' overdue' : ''}`}>
      {r.done ? (
        <button className="check checked" onClick={() => reopen(r.id)} aria-label="Reabrir">
          <Check size={16} />
        </button>
      ) : (
        <button className="check" onClick={() => complete(r.id)} aria-label="Concluir" />
      )}
      <div className="body" onClick={() => !r.done && edit(r)}>
        <span className="title">{r.title}</span>
        {r.notes && <span className="notes">{r.notes}</span>}
        {(r.due != null || r.repeat !== 'none') && (
          <span className="meta">
            {r.due != null && (
              <span><Clock size={13} /> {formatDue(r.due, now)}</span>
            )}
            {r.repeat !== 'none' && (
              <span><Repeat size={13} /> {REPEAT_LABEL[r.repeat]}</span>
            )}
          </span>
        )}
      </div>
      <div className="actions">
        {!r.done && (
          <button className="icon" onClick={() => edit(r)} aria-label="Editar"><Pencil size={16} /></button>
        )}
        <button className="icon danger" onClick={() => remove(r.id)} aria-label="Apagar"><Trash2 size={16} /></button>
      </div>
    </li>
  )

  return (
    <div className="app">
      <header>
        <div>
          <h1>Lembretes</h1>
          <p className="subtitle">
            {pendingCount === 0 ? 'Nada pendente 🎉' : `${pendingCount} pendente${pendingCount > 1 ? 's' : ''}`}
          </p>
        </div>
        <div className="head-actions">
        {permission !== 'unsupported' && (
          <button
            className={`bell ${permission}`}
            onClick={askPermission}
            disabled={permission !== 'default'}
            title={
              permission === 'granted' ? 'Notificações ativadas'
                : permission === 'denied' ? 'Notificações bloqueadas no navegador'
                : 'Ativar notificações'
            }
          >
            {permission === 'granted' ? <Bell size={18} /> : <BellOff size={18} />}
            <span>{permission === 'granted' ? 'Avisos ligados' : permission === 'denied' ? 'Avisos bloqueados' : 'Ativar avisos'}</span>
          </button>
        )}
          <button className="add" onClick={() => setForm({ ...emptyForm })} aria-label="Novo lembrete">
            <Plus size={20} /> <span>Novo</span>
          </button>
        </div>
      </header>

      {alerts.length > 0 && (
        <div className="alerts">
          {alerts.map((a) => (
            <div key={a.id} className="alert">
              <BellRing size={20} className="ring" />
              <div className="alert-text">
                <strong>{a.title}</strong>
                {a.notes && <span>{a.notes}</span>}
              </div>
              <div className="alert-actions">
                <button onClick={() => snooze(a.id, 10)}>+10 min</button>
                <button className="primary" onClick={() => complete(a.id)}>Feito</button>
              </div>
            </div>
          ))}
        </div>
      )}

      <main>
        {reminders.length === 0 && (
          <div className="empty">
            <Bell size={40} />
            <p>Nenhum lembrete ainda.</p>
            <p className="hint">Toque em <strong>+ Novo</strong>, lá em cima, para criar o primeiro.</p>
          </div>
        )}
        {deckItems.length > 0 && (
          <>
            <p className="swipe-hint">
              Arraste <strong>→</strong> para concluir · <strong>←</strong> para adiar 1h · toque para abrir · segure e puxe <strong>↓</strong> para ver o de trás
            </p>
            <Deck
              items={deckItems}
              onDone={(id) => withUndo('Concluído', () => complete(id))}
              onSnooze={(id) => withUndo('Adiado 1 hora', () => snooze(id, 60))}
              onEdit={(id) => { const r = reminders.find((x) => x.id === id); if (r) edit(r) }}
              onDelete={(id) => withUndo('Apagado', () => remove(id))}
            />
          </>
        )}
        {groups.done.length > 0 && (
          <section>
            <div className="done-header">
              <button className="link" onClick={() => setShowDone((s) => !s)}>
                {showDone ? 'Esconder' : 'Mostrar'} concluídos ({groups.done.length})
              </button>
              {showDone && (
                <button className="link danger" onClick={clearDone}><RotateCcw size={13} /> Limpar</button>
              )}
            </div>
            {showDone && <ul>{groups.done.map((r) => renderItem(r))}</ul>}
          </section>
        )}
      </main>

      {toast && (
        <div className="toast" key={toast.text + toast.undo.length}>
          <span>{toast.text}</span>
          <button onClick={() => { setReminders(toast.undo); setToast(null) }}>Desfazer</button>
        </div>
      )}

      {form && (
        <div className="overlay" onClick={() => setForm(null)}>
          <form className="sheet" onClick={(e) => e.stopPropagation()} onSubmit={save}>
            <div className="sheet-head">
              <h3>{form.id ? 'Editar lembrete' : 'Novo lembrete'}</h3>
              <button type="button" className="icon" onClick={() => setForm(null)} aria-label="Fechar"><X size={20} /></button>
            </div>

            <input
              autoFocus
              className="input big"
              placeholder="Do que você quer lembrar?"
              value={form.title}
              onChange={(e) => setForm({ ...form, title: e.target.value })}
            />
            <textarea
              className="input"
              placeholder="Detalhes (opcional)"
              rows={2}
              value={form.notes}
              onChange={(e) => setForm({ ...form, notes: e.target.value })}
            />

            <label className="label">Quando?</label>
            <div className="chips">
              {quickTimes(Date.now()).map((q) => (
                <button
                  type="button"
                  key={q.label}
                  className={`chip${form.due === toInputValue(q.ts) ? ' active' : ''}`}
                  onClick={() => setForm({ ...form, due: toInputValue(q.ts) })}
                >
                  {q.label}
                </button>
              ))}
              <button
                type="button"
                className={`chip${form.due === '' ? ' active' : ''}`}
                onClick={() => setForm({ ...form, due: '' })}
              >
                Sem data
              </button>
            </div>
            <input
              type="datetime-local"
              className="input"
              value={form.due}
              onChange={(e) => setForm({ ...form, due: e.target.value })}
            />

            {form.due && (
              <>
                <label className="label">Repetir</label>
                <select
                  className="input"
                  value={form.repeat}
                  onChange={(e) => setForm({ ...form, repeat: e.target.value as RepeatKind })}
                >
                  {(Object.keys(REPEAT_LABEL) as RepeatKind[]).map((k) => (
                    <option key={k} value={k}>{REPEAT_LABEL[k]}</option>
                  ))}
                </select>
              </>
            )}

            <button type="submit" className="save" disabled={!form.title.trim()}>
              {form.id ? 'Salvar' : 'Criar lembrete'}
            </button>
          </form>
        </div>
      )}
    </div>
  )
}
