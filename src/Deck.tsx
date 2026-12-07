import { useRef, useState } from 'react'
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
  onToggle: () => void
  onDone: () => void
  onSnooze: () => void
  onEdit: () => void
  onDelete: () => void
}

function SwipeCard({ item, index, open, onToggle, onDone, onSnooze, onEdit, onDelete }: CardProps) {
  const [dx, setDx] = useState(0)
  const [leaving, setLeaving] = useState<0 | 1 | -1>(0)
  const start = useRef<{ x: number; y: number; id: number } | null>(null)
  const dragging = useRef(false)

  function down(e: React.PointerEvent) {
    if ((e.target as HTMLElement).closest('button')) return
    start.current = { x: e.clientX, y: e.clientY, id: e.pointerId }
    dragging.current = false
  }

  function move(e: React.PointerEvent) {
    const s = start.current
    if (!s || s.id !== e.pointerId) return
    const mx = e.clientX - s.x
    const my = e.clientY - s.y
    if (!dragging.current) {
      if (Math.abs(mx) < 8) return
      if (Math.abs(my) > Math.abs(mx)) { start.current = null; return } // rolagem vertical
      dragging.current = true
      ;(e.currentTarget as HTMLElement).setPointerCapture(e.pointerId)
    }
    setDx(mx)
  }

  function up() {
    const wasDragging = dragging.current
    start.current = null
    dragging.current = false
    if (!wasDragging) { onToggle(); return }
    if (dx > SWIPE_THRESHOLD) { setLeaving(1); setTimeout(onDone, 220) }
    else if (dx < -SWIPE_THRESHOLD) { setLeaving(-1); setTimeout(onSnooze, 220) }
    else setDx(0)
  }

  const offset = leaving ? leaving * window.innerWidth : dx
  const hint = dx > 30 ? 'done' : dx < -30 ? 'snooze' : ''
  const armed = Math.abs(dx) > SWIPE_THRESHOLD

  return (
    <div
      className={`slot${open ? ' open' : ''}${index === 0 ? ' first' : ''}`}
      style={{ zIndex: index + 1 }}
    >
      <div className={`under ${hint}${armed ? ' armed' : ''}`}>
        <span className="under-done"><Check size={22} /> Feito</span>
        <span className="under-snooze">Adiar 1h <AlarmClockPlus size={22} /></span>
      </div>
      <div
        className={`card tone-${item.tone}${index % 2 ? ' alt' : ''}`}
        style={{
          transform: `translateX(${offset}px) rotate(${offset / 40}deg)`,
          transition: dx && !leaving && start.current ? 'none' : undefined,
        }}
        onPointerDown={down}
        onPointerMove={move}
        onPointerUp={up}
        onPointerCancel={() => { start.current = null; dragging.current = false; setDx(0) }}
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
  // por padrão o último cartão (o de cima da pilha) fica aberto
  const current = items.some((i) => i.id === openId) ? openId : items.at(-1)?.id ?? null

  return (
    <div className="deck">
      {items.map((item, i) => (
        <SwipeCard
          key={item.id}
          item={item}
          index={i}
          open={item.id === current}
          onToggle={() => setOpenId(item.id === current ? null : item.id)}
          onDone={() => onDone(item.id)}
          onSnooze={() => onSnooze(item.id)}
          onEdit={() => onEdit(item.id)}
          onDelete={() => onDelete(item.id)}
        />
      ))}
    </div>
  )
}
