import { useEffect } from 'react'
import { Navigate, Route, Routes, useLocation, useNavigationType } from 'react-router-dom'
import Layout from './components/Layout'
import { useAuth } from './lib/auth'
import Ask from './pages/Ask'
import About from './pages/About'
import Communities from './pages/Communities'
import CommunityDetail from './pages/CommunityDetail'
import Explore from './pages/Explore'
import Gaps from './pages/Gaps'
import Glossary from './pages/Glossary'
import Home from './pages/Home'
import Knowledge from './pages/Knowledge'
import KnowledgeDetail from './pages/KnowledgeDetail'
import Moderation from './pages/Moderation'
import NewPost from './pages/NewPost'
import NotFound from './pages/NotFound'
import OralArchive from './pages/OralArchive'
import OralRecordDetail from './pages/OralRecordDetail'
import Notifications from './pages/Notifications'
import OrganisationDetail from './pages/OrganisationDetail'
import Organisations from './pages/Organisations'
import RecordOral from './pages/RecordOral'
import PostDetail from './pages/PostDetail'
import Profile from './pages/Profile'
import Saved from './pages/Saved'
import SearchPage from './pages/SearchPage'
import SignIn from './pages/SignIn'

/**
 * Start a new page at the top — but only when it is actually a new page.
 *
 * Going back is not navigation to somewhere new, it is a return to somewhere the
 * reader has already been, and they expect to find it as they left it. Scrolling to
 * the top on a POP both loses their place and overwrites the position the feed had
 * saved for exactly this moment, so the restore had nothing left to restore to.
 */
function ScrollToTop() {
  const { pathname, search } = useLocation()
  const navigationType = useNavigationType()

  useEffect(() => {
    if (navigationType === 'POP') return
    window.scrollTo({ top: 0, behavior: 'auto' })
  }, [pathname, search, navigationType])

  return null
}

function RequireAuth({ children }) {
  const { signedIn, ready } = useAuth()
  const location = useLocation()
  if (!ready) return null
  if (!signedIn) {
    return <Navigate to="/signin" replace state={{ from: location.pathname + location.search }} />
  }
  return children
}

export default function App() {
  return (
    <>
      <ScrollToTop />
      <Routes>
        <Route element={<Layout />}>
          <Route path="/" element={<Home />} />
          <Route path="/ask" element={<Ask />} />
          <Route path="/explore" element={<Explore />} />
          <Route path="/communities" element={<Communities />} />
          <Route path="/c/:slug" element={<CommunityDetail />} />
          <Route path="/posts/:id" element={<PostDetail />} />
          <Route path="/knowledge" element={<Knowledge />} />
          <Route path="/knowledge/:id" element={<KnowledgeDetail />} />
          <Route path="/search" element={<SearchPage />} />
          <Route path="/people/:handle" element={<Profile />} />
          <Route path="/moderation" element={<Moderation />} />
          <Route path="/gaps" element={<Gaps />} />
          <Route path="/oral" element={<OralArchive />} />
          <Route
            path="/oral/new"
            element={
              <RequireAuth>
                <RecordOral />
              </RequireAuth>
            }
          />
          <Route path="/oral/:id" element={<OralRecordDetail />} />
          <Route path="/glossary" element={<Glossary />} />
          <Route path="/organisations" element={<Organisations />} />
          <Route path="/org/:slug" element={<OrganisationDetail />} />
          <Route path="/about" element={<About />} />
          <Route path="/signin" element={<SignIn />} />
          <Route
            path="/notifications"
            element={
              <RequireAuth>
                <Notifications />
              </RequireAuth>
            }
          />
          <Route
            path="/new"
            element={
              <RequireAuth>
                <NewPost />
              </RequireAuth>
            }
          />
          <Route
            path="/saved"
            element={
              <RequireAuth>
                <Saved />
              </RequireAuth>
            }
          />
          <Route path="*" element={<NotFound />} />
        </Route>
      </Routes>
    </>
  )
}
