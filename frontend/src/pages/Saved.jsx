import { useState } from 'react'
import { Link } from 'react-router-dom'
import { api } from '../lib/api'
import { useAsync, useDocumentTitle } from '../lib/hooks'
import KnowledgeTile from '../components/KnowledgeTile'
import PostList from '../components/PostList'
import { Chip, Empty, ErrorState, Icons, Loading, SectionHead } from '../components/ui'

export default function Saved() {
  useDocumentTitle('Saved')
  const [tab, setTab] = useState('cards')

  const { data, error, loading, reload } = useAsync(
    () =>
      Promise.all([api.savedCards(), api.savedPosts()]).then(([cards, posts]) => ({
        cards,
        posts,
      })),
    [],
  )

  const cards = data?.cards || []
  const posts = data?.posts || []
  const nothingSaved = data && cards.length === 0 && posts.length === 0
  const active = tab === 'cards' ? cards : posts

  return (
    <div className="wrap">
      <SectionHead
        as="h1"
        title="Saved"
        sub="Your own shelf. Saving is private — it changes nothing about how anything ranks for anyone else, which is what keeps it usable as a genuine bookmark."
      />

      {loading && <Loading />}
      {error && <ErrorState error={error} onRetry={reload} />}

      {nothingSaved && (
        <Empty
          title="Nothing saved yet"
          action={
            <div className="row-wrap" style={{ gap: 10, justifyContent: 'center' }}>
              <Link to="/knowledge" className="btn btn-primary btn-sm">
                Browse the knowledge base
              </Link>
              <Link to="/explore" className="btn btn-sm">
                Read the discussions
              </Link>
            </div>
          }
        >
          Save a knowledge card you will need at sowing, or a discussion you want to come back
          to next season.
        </Empty>
      )}

      {data && !nothingSaved && (
        <>
          <div className="row-wrap" style={{ marginBottom: 20 }}>
            <Chip as="button" active={tab === 'cards'} onClick={() => setTab('cards')}>
              {Icons.book(13)} Knowledge cards ({cards.length})
            </Chip>
            <Chip as="button" active={tab === 'posts'} onClick={() => setTab('posts')}>
              {Icons.comment(13)} Discussions ({posts.length})
            </Chip>
          </div>

          {active.length === 0 ? (
            <Empty
              title={tab === 'cards' ? 'No saved knowledge cards' : 'No saved discussions'}
              action={
                <Link
                  to={tab === 'cards' ? '/knowledge' : '/explore'}
                  className="btn btn-primary btn-sm"
                >
                  {tab === 'cards' ? 'Browse the knowledge base' : 'Read the discussions'}
                </Link>
              }
            >
              {tab === 'cards'
                ? 'Cards are the distilled, cited version — the ones worth keeping for a season.'
                : 'Discussions are the raw material, with the conditions attached.'}
            </Empty>
          ) : tab === 'cards' ? (
            <div className="grid cols-3">
              {cards.map((card, index) => (
                <KnowledgeTile key={card.id} card={card} index={index} />
              ))}
            </div>
          ) : (
            <PostList posts={posts} />
          )}
        </>
      )}
    </div>
  )
}
