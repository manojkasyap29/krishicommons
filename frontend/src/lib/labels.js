/** Human labels for the controlled vocabulary, in one place. */

export const POST_TYPES = {
  question: {
    label: 'Question',
    desc: 'Ask the community something specific about your field, pond or herd.',
  },
  field_note: {
    label: 'Field note',
    desc: 'What you did, what happened, and the conditions it happened in.',
  },
  how_to: {
    label: 'How-to',
    desc: 'A documented process with materials, steps, cost and outcome.',
  },
  experiment: {
    label: 'Experiment',
    desc: 'A comparison between two methods, inputs or varieties.',
  },
  local_practice: {
    label: 'Local practice',
    desc: 'Traditional or inherited practice, recorded with its place and season.',
  },
  opportunity: {
    label: 'Opportunity',
    desc: 'Work, machinery, training, internships or collaboration.',
  },
  research_summary: {
    label: 'Research summary',
    desc: 'A paper or official recommendation explained in plain language.',
  },
  alert: {
    label: 'Alert',
    desc: 'A local pest, disease, weather or market issue others should check.',
  },
}

export const EVIDENCE = {
  field_experience: {
    label: 'Field experience',
    desc: 'One contributor’s own result. Valuable, but not a general recommendation.',
  },
  community_confirmed: {
    label: 'Community confirmed',
    desc: 'Several contributors report the same outcome in comparable conditions.',
  },
  expert_reviewed: {
    label: 'Expert reviewed',
    desc: 'Checked by a verified scientist, KVK staff member or qualified reviewer.',
  },
  research_backed: {
    label: 'Research backed',
    desc: 'Supported by published research or an official recommendation.',
  },
}

export const SEASONS = {
  kharif: 'Kharif',
  rabi: 'Rabi',
  zaid: 'Zaid',
  perennial: 'Perennial',
  year_round: 'Year round',
  other: 'Other',
}

export const ROLES = {
  farmer: 'Farmer',
  farm_labourer: 'Farm labourer',
  fisher: 'Fisher',
  aquaculture_worker: 'Aquaculture worker',
  nursery_grower: 'Nursery grower',
  home_grower: 'Home grower',
  student: 'Student',
  teacher: 'Teacher',
  scientist: 'Scientist',
  kvk_staff: 'KVK staff',
  fpo: 'FPO',
  cooperative: 'Co-operative',
  ngo: 'NGO',
  startup: 'Startup',
  buyer: 'Buyer',
  technician: 'Technician',
  machinery_owner: 'Machinery owner',
  other: 'Other',
}

export const VERIFICATION = {
  unverified: 'Unverified',
  phone_verified: 'Phone verified',
  organisation_verified: 'Organisation verified',
  document_verified: 'Document verified',
}

export const CARD_STATUS = {
  draft: 'Draft',
  under_review: 'Under review',
  published: 'Published',
  archived: 'Archived',
}

export const SIGNALS = {
  tried_this: 'I tried this',
  worked_here: 'Worked in my region',
  needs_verification: 'Needs verification',
}

export const REPORT_REASONS = {
  misinformation: 'Misleading or unsafe information',
  spam_or_promotion: 'Spam or hidden product promotion',
  abusive: 'Abusive or harassing',
  off_topic: 'Off topic for this community',
  scam: 'Scam or fraud attempt',
  other: 'Something else',
}

export const TAG_CATEGORIES = {
  domain: 'Domain',
  crop: 'Crop',
  livestock: 'Livestock',
  fishery: 'Fishery',
  location: 'Location',
  season: 'Season',
  method: 'Method',
  language: 'Language',
  other: 'Other',
}

export const GLOSSARY_CATEGORIES = {
  crop: 'Crop',
  pest: 'Pest',
  disease: 'Disease',
  tool: 'Tool',
  practice: 'Practice',
  fish: 'Fish',
  livestock: 'Livestock',
  soil: 'Soil',
  weather: 'Weather',
}

export const ORG_TYPES = {
  fpo: 'Farmer producer organisation',
  cooperative: 'Co-operative',
  kvk: 'Krishi Vigyan Kendra',
  university: 'University',
  ngo: 'NGO',
  startup: 'Startup',
  department: 'Government department',
}

export const NOTIFICATION_KINDS = {
  reply: 'Reply',
  card_created: 'Knowledge card',
  card_published: 'Published',
  report_resolved: 'Moderation',
  translation_added: 'Translation',
}

export const TRANSLATION_STATUS = {
  draft: 'Awaiting review',
  published: 'Reviewed',
}

export const glossaryCategory = (key) => GLOSSARY_CATEGORIES[key] || key
export const orgType = (key) => ORG_TYPES[key] || key
export const notificationKind = (key) => NOTIFICATION_KINDS[key] || key
export const translationStatus = (key) => TRANSLATION_STATUS[key] || key

export const postType = (key) => POST_TYPES[key]?.label || key
export const evidence = (key) => EVIDENCE[key]?.label || key
export const season = (key) => SEASONS[key] || key
export const role = (key) => ROLES[key] || key
export const verification = (key) => VERIFICATION[key] || key
export const cardStatus = (key) => CARD_STATUS[key] || key
export const signal = (key) => SIGNALS[key] || key
export const reportReason = (key) => REPORT_REASONS[key] || key

/** "3 days ago" style, kept short for dense lists. */
export function timeAgo(iso) {
  if (!iso) return ''
  const then = new Date(iso).getTime()
  if (Number.isNaN(then)) return ''
  const seconds = Math.floor((Date.now() - then) / 1000)
  if (seconds < 60) return 'just now'
  const minutes = Math.floor(seconds / 60)
  if (minutes < 60) return `${minutes} min ago`
  const hours = Math.floor(minutes / 60)
  if (hours < 24) return `${hours} hr ago`
  const days = Math.floor(hours / 24)
  if (days < 30) return `${days} day${days === 1 ? '' : 's'} ago`
  const months = Math.floor(days / 30)
  if (months < 12) return `${months} month${months === 1 ? '' : 's'} ago`
  const years = Math.floor(months / 12)
  return `${years} year${years === 1 ? '' : 's'} ago`
}

export function longDate(iso) {
  if (!iso) return ''
  const date = new Date(iso)
  if (Number.isNaN(date.getTime())) return ''
  return date.toLocaleDateString('en-IN', { day: 'numeric', month: 'long', year: 'numeric' })
}

export function initials(name) {
  if (!name) return '?'
  const parts = name.trim().split(/\s+/).filter(Boolean)
  if (parts.length === 0) return '?'
  if (parts.length === 1) return parts[0].slice(0, 2).toUpperCase()
  return (parts[0][0] + parts[parts.length - 1][0]).toUpperCase()
}

export function placeOf(profile) {
  if (!profile) return ''
  return [profile.district, profile.state].filter(Boolean).join(', ')
}

export function compact(n) {
  if (n === null || n === undefined) return '0'
  if (n < 1000) return String(n)
  if (n < 100000) return `${(n / 1000).toFixed(n < 10000 ? 1 : 0)}k`
  return `${(n / 100000).toFixed(1)} lakh`
}
