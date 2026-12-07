import { useEffect, useRef, useState } from 'react'
import { Check, Clock, Pencil, Repeat, Trash2, AlarmClockPlus } from 'lucide-react'

export type Tone = 'overdue' | 'today' | 'upcoming' | 'nodate'

export interface DeckItem {
  id: string
  title: string
  notes: string
  when: string | null
  repeatLabel: string | null
  tone: Tone
}

const TONE_LABEL: Record<Tone, string> = {
  overdue: 'Atrasado',
  today: 'Hoje',
  upcoming: 'Próximo',
  nodate: 'Sem data',
}

const SWIPE_THRESHOLD = 90

interface CardProps {
  item: DeckItem
  index: number
  open: boolean
  pullY: number // deslocamento vertical vindo do cartão segurado (este ou um de trás)
  held: boolean
  onToggle: () => void
  onDone: () => void
  onSnooze: () => void
  onEdit: () => void
  onDelete: () => void
  onHold: () => void
  onPull: (dy: number) => void
  onRelease: (dy: number) => void
}

const HOLD_MS = 280
const PULL_THRESHOLD = 60

function SwipeCard({
  item, index, open, pullY, held, onToggle, onDone, onSnooze, onEdit, onDelete, onHold, onPull, onRelease,
}: CardProps) {
  const [dx, setDx] = useState(0)
  const [leaving, setLeaving] = useState<0 | 1 | -1>(0)
  const start = useRef<{ x: number; y: number; id: number } | null>(null)
  const mode = useRef<'idle' | 'swipe' | 'hold'>('idle')
  const timer = useRef<number | undefined>(undefined)
  const lastDy = useRef(0)
  const cardRef = useRef<HTMLDivElement>(null)

  // enquanto o cartão está "segurado", impede a página de rolar
  useEffect(() => {
    const el = cardRef.current
    if (!el) return
    const block = (e: TouchEvent) => { if (mode.current === 'hold') e.preventDefault() }
    el.addEventListener('touchmove', block, { passive: false })
    return () => el.removeEventListener('touchmove', block)
  }, [])

  function reset() {
    clearTimeout(timer.current)
    start.current = null
    mode.current = 'idle'
  }

  function down(e: React.PointerEvent) {
    if ((e.target as HTMLElement).closest('button')) return
    start.current = { x: e.clientX, y: e.clientY, id: e.pointerId }
    mode.current = 'idle'
    lastDy.current = 0
    const target = e.currentTarget as HTMLElement
    const pid = e.pointerId
    timer.current = window.setTimeout(() => {
      if (!start.current) return
      mode.current = 'hold'
      try { target.setPointerCapture(pid) } catch { /* ok */ }
      navigator.vibrate?.(12)
      onHold()
    }, HOLD_MS)
  }

  function move(e: React.PointerEvent) {
    const s = start.current
    if (!s || s.id !== e.pointerId) return
    const mx = e.clientX - s.x
    const my = e.clientY - s.y
    if (mode.current === 'hold') {
      lastDy.current = Math.max(0, my)
      onPull(lastDy.current)
      return
    }
    if (mode.current === 'idle') {
      if (Math.abs(mx) < 8 && Math.abs(my) < 8) return
      clearTimeout(timer.current)
      if (Math.abs(my) > Math.abs(mx)) { start.current = null; return } // rolagem vertical
      mode.current = 'swipe'
      ;(e.currentTarget as HTMLElement).setPointerCapture(e.pointerId)
    }
    setDx(mx)
  }

  function up() {
    const m = mode.current
    if (!start.current && m === 'idle') return
    reset()
    if (m === 'hold') { onRelease(lastDy.current); return }
    if (m === 'idle') { onToggle(); return }
    if (dx > SWIPE_THRESHOLD) { setLeaving(1); setTimeout(onDone, 220) }
    else if (dx < -SWIPE_THRESHOLD) { setLeaving(-1); setTimeout(onSnooze, 220) }
    else setDx(0)
  }

  function cancel() {
    const m = mode.current
    reset()
    setDx(0)
    if (m === 'hold') onRelease(0)
  }

  const offset = leaving ? leaving * window.innerWidth : dx
  const hint = dx > 30 ? 'done' : dx < -30 ? 'snooze' : ''
  const armed = Math.abs(dx) > SWIPE_THRESHOLD

  return (
    <div
      className={`slot${open ? ' open' : ''}${index === 0 ? ' first' : ''}${held ? ' held' : ''}${pullY ? ' pulling' : ''}`}
      style={{ zIndex: index + 1, transform: pullY ? `translateY(${pullY}px)` : undefined }}
    >
      <div className={`under ${hint}${armed ? ' armed' : ''}`}>
        <span className="under-done"><Check size={22} /> Feito</span>
        <span className="under-snooze">Adiar 1h <AlarmClockPlus size={22} /></span>
      </div>
      <div
        className={`card tone-${item.tone}${index % 2 ? ' alt' : ''}`}
        ref={cardRef}
        style={{
          transform: `translateX(${offset}px) rotate(${offset / 40}deg)`,
          transition: dx && !leaving && start.current ? 'none' : undefined,
        }}
        onPointerDown={down}
        onPointerMove={move}
        onPointerUp={up}
        onPointerCancel={cancel}
        onContextMenu={(e) => e.preventDefault()}
      >
        <div className="card-head">
          <span className="card-title">{item.title}</span>
          {item.when && <span className="card-when">{item.when}</span>}
        </div>
        <div className="card-body">
          <span className="tag">{TONE_LABEL[item.tone]}</span>
          {item.notes && <p className="card-notes">{item.notes}</p>}
          <div className="card-meta">
            {item.when && <span><Clock size={14} /> {item.when}</span>}
            {item.repeatLabel && <span><Repeat size={14} /> {item.repeatLabel}</span>}
          </div>
          <div className="card-actions">
            <button onClick={onEdit}><Pencil size={15} /> Editar</button>
            <button onClick={onDelete}><Trash2 size={15} /> Apagar</button>
            <button className="solid" onClick={onDone}><Check size={15} /> Feito</button>
          </div>
        </div>
      </div>
    </div>
  )
}

interface DeckProps {
  items: DeckItem[]
  onDone: (id: string) => void
  onSnooze: (id: string) => void
  onEdit: (id: string) => void
  onDelete: (id: string) => void
}

export default function Deck({ items, onDone, onSnooze, onEdit, onDelete }: DeckProps) {
  const [openId, setOpenId] = useState<string | null>(null)
  const [pull, setPull] = useState<{ index: number; dy: number } | null>(null)
  // por padrão o último cartão (o da frente) fica aberto
  const current = items.some((i) => i.id === openId) ? openId : items.at(-1)?.id ?? null

  // segurar um cartão e puxar para baixo: ele e os da frente descem, revelando o de trás
  function release(index: number, dy: number) {
    setPull(null)
    if (dy > PULL_THRESHOLD && index > 0) setOpenId(items[index - 1].id)
  }

  return (
    <div className={`deck${pull ? ' dragging' : ''}`}>
      {items.map((item, i) => (
        <SwipeCard
          key={item.id}
          item={item}
          index={i}
          open={item.id === current}
          held={pull?.index === i}
          pullY={pull && i >= pull.index ? pull.dy : 0}
          onToggle={() => setOpenId(item.id === current ? null : item.id)}
          onDone={() => onDone(item.id)}
          onSnooze={() => onSnooze(item.id)}
          onEdit={() => onEdit(item.id)}
          onDelete={() => onDelete(item.id)}
          onHold={() => setPull({ index: i, dy: 0 })}
          onPull={(dy) => setPull({ index: i, dy })}
          onRelease={(dy) => release(i, dy)}
        />
      ))}
    </div>
  )
}
