import { Link } from 'react-router-dom'
import { api } from '../lib/api'
import { useAsync, useDocumentTitle } from '../lib/hooks'
import { TAG_CATEGORIES } from '../lib/labels'
import KnowledgeTile from '../components/KnowledgeTile'
import PostList from '../components/PostList'
import { Empty, ErrorState, Icons, Loading, SectionHead } from '../components/ui'

export default function Gaps() {
  useDocumentTitle('Knowledge gaps')
  const { data, error, loading, reload } = useAsync(() => api.gaps(), [])

  return (
    <div className="wrap">
      <SectionHead
        as="h1"
        title="What this commons does not know yet"
        sub="Most platforms only show what they have. A commons is more useful when it is honest about what is missing — questions nobody answered, topics people keep asking about with no card behind them, cards stuck in review, and knowledge that exists in only one language."
      />

      {loading && <Loading />}
      {error && <ErrorState error={error} onRetry={reload} />}

      {data && (
        <div className="stack" style={{ gap: 48 }}>
          <section>
            <SectionHead
              title="Questions nobody has answered"
              sub="Oldest first. Someone has been waiting on a specific, local answer."
              action={
                <Link to="/explore?unanswered=true" className="btn btn-sm">
                  See all
                </Link>
              }
            />
            {data.unanswered.length === 0 ? (
              <Empty title="Every question has a reply">
                That is a genuinely good sign — and an unusual one.
              </Empty>
            ) : (
              <PostList posts={data.unanswered} />
            )}
          </section>

          <section>
            <SectionHead
              title="Topics with questions but no knowledge card"
              sub="People keep asking about these and nothing has been distilled yet. Each one is a card waiting to be written."
            />
            {data.uncoveredTopics.length === 0 ? (
              <Empty title="No uncovered topics">
                Every topic that has been asked about has at least one published card.
              </Empty>
            ) : (
              <div className="card card-pad">
                {data.uncoveredTopics.map((topic, index) => (
                  <div
                    key={topic.tagSlug}
                    className="between rise"
                    style={{
                      animationDelay: `${Math.min(index, 8) * 40}ms`,
                      padding: '13px 0',
                      borderBottom:
                        index === data.uncoveredTopics.length - 1
                          ? 'none'
                          : '1px solid var(--line)',
                    }}
                  >
                    <div style={{ minWidth: 0 }}>
                      <div className="row-wrap" style={{ gap: 8 }}>
                        <span className="small strong">{topic.tagName}</span>
                        <span className="badge">
                          {TAG_CATEGORIES[topic.category] || topic.category}
                        </span>
                      </div>
                      <div className="tiny muted" style={{ marginTop: 3 }}>
                        {topic.questionCount} {topic.questionCount === 1 ? 'question' : 'questions'}
                        {' · '}
                        {topic.answeredCount} with replies
                        {topic.answeredCount > 0
                          ? ' — there may already be enough here to distil'
                          : ' — still unanswered'}
                      </div>
                    </div>
                    <Link
                      to={`/explore?tag=${topic.tagSlug}&type=question`}
                      className="btn btn-sm"
                      style={{ flexShrink: 0 }}
                    >
                      Read the questions
                    </Link>
                  </div>
                ))}
              </div>
            )}
          </section>

          <section>
            <SectionHead
              title="Cards held under review"
              sub="Published as a record of practice, not as a recommendation, until a claim is settled or a source is attached."
            />
            {data.awaitingReview.length === 0 ? (
              <Empty title="Nothing waiting on review">
                No card is currently held pending verification.
              </Empty>
            ) : (
              <div className="grid cols-3">
                {data.awaitingReview.map((card, index) => (
                  <KnowledgeTile key={card.id} card={card} index={index} />
                ))}
              </div>
            )}
          </section>

          <section>
            <SectionHead
              title="Knowledge that exists in only one language"
              sub="A card nobody in the district can read is not reaching the people whose knowledge it is."
            />
            {data.needsTranslation.length === 0 ? (
              <Empty title="Every published card has a translation">
                Unlikely this early, but a good target.
              </Empty>
            ) : (
              <div className="grid cols-3">
                {data.needsTranslation.map((card, index) => (
                  <KnowledgeTile key={card.id} card={card} index={index} />
                ))}
              </div>
            )}
          </section>

          <div className="panel">
            <h4 className="row" style={{ gap: 7 }}>
              {Icons.gap(15)} Why this page exists
            </h4>
            <p className="small muted" style={{ margin: '8px 0 0' }}>
              A knowledge commons fails quietly: not by filling with bad content, but by never
              getting around to the things people actually needed. Naming the gaps makes them
              work items a community can pick up, and makes it obvious when a whole domain or
              district is being neglected.
            </p>
          </div>
        </div>
      )}
    </div>
  )
}
