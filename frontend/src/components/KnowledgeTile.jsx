import { Link } from 'react-router-dom'
import { EvidenceBadge, Icons, SmartImage, StatusBadge } from './ui'
import { cardStatus, longDate, season as seasonLabel } from '../lib/labels'

export default function KnowledgeTile({ card, index = 0, compactMode = false }) {
  const where = [card.applicableDistricts, card.applicableStates].filter(Boolean).join(', ')

  return (
    <article
      className="card rise"
      style={{ animationDelay: `${Math.min(index, 8) * 50}ms`, display: 'flex', flexDirection: 'column' }}
    >
      {!compactMode && (
        <Link to={`/knowledge/${card.id}`} aria-hidden="true" tabIndex={-1}>
          <SmartImage src={card.imageUrl} alt="" ratio="ratio-wide" />
        </Link>
      )}

      <div className="card-pad" style={{ display: 'flex', flexDirection: 'column', gap: 10, flex: 1 }}>
        <div className="row-wrap">
          <EvidenceBadge level={card.evidenceLevel} />
          {card.status !== 'published' && (
            <StatusBadge status={card.status} label={cardStatus(card.status)} />
          )}
        </div>

        <h3 style={{ fontSize: '1.08rem' }}>
          <Link to={`/knowledge/${card.id}`}>{card.title}</Link>
        </h3>

        <p className="small muted clamp-3" style={{ margin: 0 }}>
          {card.summary}
        </p>

        <div className="spacer" />

        <dl className="kv tiny" style={{ gridTemplateColumns: '92px minmax(0,1fr)', gap: '4px 10px' }}>
          {where && (
            <>
              <dt>Applies to</dt>
              <dd>{where}</dd>
            </>
          )}
          {card.season && (
            <>
              <dt>Season</dt>
              <dd>{seasonLabel(card.season)}</dd>
            </>
          )}
          <dt>Version</dt>
          <dd>
            v{card.version}
            {card.lastReviewedAt ? ` · reviewed ${longDate(card.lastReviewedAt)}` : ' · not yet reviewed'}
          </dd>
        </dl>

        <div className="row tiny dim" style={{ gap: 14, paddingTop: 2 }}>
          <span className="row" style={{ gap: 5 }}>
            {Icons.book(13)} Knowledge card
          </span>
          {card.originPostId && (
            <span className="row" style={{ gap: 5 }}>
              {Icons.comment(13)} From a discussion
            </span>
          )}
        </div>
      </div>
    </article>
  )
}
