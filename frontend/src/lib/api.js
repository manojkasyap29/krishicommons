const TOKEN_KEY = 'krishi.token'

export function getToken() {
  try {
    return localStorage.getItem(TOKEN_KEY)
  } catch {
    return null
  }
}

export function setToken(token) {
  try {
    if (token) localStorage.setItem(TOKEN_KEY, token)
    else localStorage.removeItem(TOKEN_KEY)
  } catch {
    /* private browsing — the session simply will not persist */
  }
}

export class ApiError extends Error {
  constructor(message, { status, code, details } = {}) {
    super(message)
    this.status = status
    this.code = code
    this.details = details
  }
}

/**
 * One request path for the whole app. It attaches the bearer token, unwraps the
 * server's {error:{code,message}} envelope, and gives rate limiting (429) a
 * readable message instead of a silent failure.
 */
async function request(path, { method = 'GET', body, isForm = false } = {}) {
  const headers = {}
  const token = getToken()
  if (token) headers.Authorization = `Bearer ${token}`
  if (body && !isForm) headers['Content-Type'] = 'application/json'

  let response
  try {
    response = await fetch(`/api/v1${path}`, {
      method,
      headers,
      body: isForm ? body : body ? JSON.stringify(body) : undefined,
    })
  } catch {
    throw new ApiError('Cannot reach the server. Is the backend running on port 8080?', {
      status: 0,
      code: 'network',
    })
  }

  if (response.status === 204) return null

  let payload = null
  const text = await response.text()
  if (text) {
    try {
      payload = JSON.parse(text)
    } catch {
      payload = null
    }
  }

  if (!response.ok) {
    if (response.status === 429) {
      const retry = response.headers.get('Retry-After')
      throw new ApiError(
        payload?.error?.message ||
          `Too many requests. Try again in ${retry || 'a moment'}${retry ? 's' : ''}.`,
        { status: 429, code: 'rate_limited' },
      )
    }
    throw new ApiError(payload?.error?.message || `Request failed (${response.status})`, {
      status: response.status,
      code: payload?.error?.code,
      details: payload?.error?.details,
    })
  }

  return payload
}

const qs = (params) => {
  const search = new URLSearchParams()
  Object.entries(params || {}).forEach(([key, value]) => {
    if (value === undefined || value === null || value === '' || value === false) return
    search.set(key, String(value))
  })
  const out = search.toString()
  return out ? `?${out}` : ''
}

export const api = {
  // auth
  requestOtp: (phone) => request('/auth/otp/request', { method: 'POST', body: { phone } }),
  verifyOtp: (body) => request('/auth/otp/verify', { method: 'POST', body }),
  login: (body) => request('/auth/login', { method: 'POST', body }),
  me: () => request('/auth/me'),

  // platform
  meta: () => request('/meta'),

  // Answering service, proxied by the Spring API so the browser never talks to it
  // directly and the asker's district can be filled in from their profile.
  ask: (body) => request('/ask', { method: 'POST', body }),
  askHealth: () => request('/ask/health'),
  stats: () => request('/stats'),
  contributors: () => request('/contributors'),
  search: (q) => request(`/search${qs({ q })}`),

  // communities
  communities: () => request('/communities'),
  myCommunities: () => request('/communities/mine'),
  community: (slug) => request(`/communities/${slug}`),
  toggleMembership: (slug) => request(`/communities/${slug}/membership`, { method: 'POST' }),

  // posts
  posts: (params) => request(`/posts${qs(params)}`),
  post: (id) => request(`/posts/${id}`),
  createPost: (body) => request('/posts', { method: 'POST', body }),
  votePost: (id) => request(`/posts/${id}/vote`, { method: 'POST' }),
  savePost: (id) => request(`/posts/${id}/save`, { method: 'POST' }),
  savedPosts: () => request('/posts/saved'),
  conversionCandidates: () => request('/posts/conversion-candidates'),
  comments: (id) => request(`/posts/${id}/comments`),
  addComment: (id, body) => request(`/posts/${id}/comments`, { method: 'POST', body }),
  voteComment: (id) => request(`/comments/${id}/vote`, { method: 'POST' }),
  tags: (category) => request(`/tags${qs({ category })}`),

  // knowledge
  cards: (params) => request(`/knowledge-cards${qs(params)}`),
  featuredCards: () => request('/knowledge-cards/featured'),
  savedCards: () => request('/knowledge-cards/saved'),
  card: (id) => request(`/knowledge-cards/${id}`),
  convertToCard: (postId, body) =>
    request(`/knowledge-cards/from-post/${postId}`, { method: 'POST', body }),
  updateCard: (id, body) => request(`/knowledge-cards/${id}`, { method: 'PATCH', body }),
  saveCard: (id) => request(`/knowledge-cards/${id}/save`, { method: 'POST' }),

  // profiles
  profile: (handle) => request(`/profiles/${handle}`),
  profilePosts: (handle) => request(`/profiles/${handle}/posts`),

  // moderation
  report: (body) => request('/reports', { method: 'POST', body }),
  reports: (status) => request(`/moderation/reports${qs({ status })}`),
  resolveReport: (id, body) =>
    request(`/moderation/reports/${id}/resolve`, { method: 'POST', body }),

  // following and notifications
  followPost: (id) => request(`/posts/${id}/follow`, { method: 'POST' }),
  notifications: (limit = 30) => request(`/notifications${qs({ limit })}`),
  unreadCount: () => request('/notifications/unread-count'),
  markNotificationRead: (id) => request(`/notifications/${id}/read`, { method: 'POST' }),
  markAllNotificationsRead: () => request('/notifications/read-all', { method: 'POST' }),

  // languages and translation
  languages: () => request('/languages'),
  translations: (cardId) => request(`/knowledge-cards/${cardId}/translations`),
  addTranslation: (cardId, body) =>
    request(`/knowledge-cards/${cardId}/translations`, { method: 'POST', body }),
  updateTranslation: (id, body) =>
    request(`/knowledge-cards/translations/${id}`, { method: 'PATCH', body }),

  // export — returns a browser-downloadable URL, not a fetch
  exportUrl: (cardId, format = 'md') => `/api/v1/knowledge-cards/${cardId}/export?format=${format}`,

  // local terminology
  glossary: (params) => request(`/glossary${qs(params)}`),
  addTerm: (body) => request('/glossary', { method: 'POST', body }),

  // organisations
  organisations: () => request('/organisations'),
  organisation: (slug) => request(`/organisations/${slug}`),
  profileOrganisations: (handle) => request(`/profiles/${handle}/organisations`),

  // oral knowledge archive
  oralRecords: (params) => request(`/oral-records${qs(params)}`),
  recentOral: () => request('/oral-records/recent'),
  oralRecord: (id) => request(`/oral-records/${id}`),
  createOralRecord: (body) => request('/oral-records', { method: 'POST', body }),
  updateOralRecord: (id, body) => request(`/oral-records/${id}`, { method: 'PATCH', body }),
  convertOralToCard: (recordId, body) =>
    request(`/knowledge-cards/from-oral/${recordId}`, { method: 'POST', body }),

  // knowledge gaps
  gaps: () => request('/gaps'),

  // media
  uploadMedia: (file, kind) => {
    const form = new FormData()
    form.append('file', file)
    if (kind) form.append('kind', kind)
    return request('/media', { method: 'POST', body: form, isForm: true })
  },
  mediaStatus: (id) => request(`/media/${id}/status`),
}
