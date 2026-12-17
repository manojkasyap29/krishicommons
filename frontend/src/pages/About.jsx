import { Link } from 'react-router-dom'
import { useDocumentTitle } from '../lib/hooks'
import { EVIDENCE, POST_TYPES } from '../lib/labels'
import { EvidenceBadge, SectionHead, SmartImage } from '../components/ui'

const DOMAINS = [
  'Field crops',
  'Horticulture and fruit',
  'Floriculture',
  'Fisheries, aquaculture and marine livelihoods',
  'Dairy, poultry and livestock',
  'Beekeeping and sericulture',
  'Forestry and agroforestry',
  'Soil, water, irrigation and climate',
  'Agri labour, machinery and logistics',
  'Storage, processing and post-harvest',
  'Home and terrace growing',
  'Teaching, research and extension',
]

export default function About() {
  useDocumentTitle('About')

  return (
    <div className="wrap">
      <div className="read" style={{ marginBottom: 44 }}>
        <p className="eyebrow">About</p>
        <h1>A knowledge commons, not a feed</h1>
        <p className="lead" style={{ marginTop: 14 }}>
          Practical agricultural knowledge in India is real, but it is also perishable. It lives
          in WhatsApp groups, in individual memory, and in conversations that nobody writes
          down. It is rarely searchable, rarely tagged to the place and season it came from, and
          almost never separated from marketing.
        </p>
        <p className="lead">
          Krishi Commons exists to hold that knowledge properly: recorded with its conditions,
          labelled with its evidence, discussed openly, distilled when it proves useful, and kept
          for the people who come next.
        </p>
      </div>

      <div className="card" style={{ marginBottom: 48 }}>
        <SmartImage
          src="https://images.unsplash.com/photo-1633410195091-bd66114cef5f?auto=format&fit=crop&w=1400&q=80"
          alt="A group of people working together in a field"
          ratio="ratio-wide"
        />
      </div>

      <section className="read" style={{ marginBottom: 48 }} id="what">
        <SectionHead title="What this is, and what it is not" />
        <div className="grid cols-2" style={{ gap: 20 }}>
          <div className="panel">
            <h4>It is</h4>
            <ul className="small muted" style={{ margin: '8px 0 0', paddingLeft: '1.1em' }}>
              <li>A community-moderated commons for every agricultural and allied domain.</li>
              <li>A place where discussions become structured, cited, versioned knowledge.</li>
              <li>Open to read for anyone, and open about how it is moderated.</li>
              <li>Built around local context: district, season, crop, species, method.</li>
            </ul>
          </div>
          <div className="panel">
            <h4>It is not</h4>
            <ul className="small muted" style={{ margin: '8px 0 0', paddingLeft: '1.1em' }}>
              <li>An advice app that tells you what to do on your land today.</li>
              <li>A marketplace, an input shop, or a payments platform.</li>
              <li>An entertainment feed ranked by popularity.</li>
              <li>A source of official agricultural recommendations.</li>
            </ul>
          </div>
        </div>
      </section>

      <section style={{ marginBottom: 48 }} id="principles">
        <SectionHead
          title="The principles this is built on"
          sub="These are product commitments, not aspirations — each one shows up in the interface."
        />
        <div className="grid cols-3">
          {[
            [
              'Discussion must become knowledge',
              'A thread that helped someone is converted into a reusable, cited card — not left to sink down a feed.',
            ],
            [
              'Local context is mandatory',
              'Every post carries place, season and conditions. A practice that works in Kerala can fail in Rajasthan.',
            ],
            [
              'Experience is not science, and the UI says so',
              'Four evidence labels keep one grower’s result visibly distinct from a reviewed finding.',
            ],
            [
              'No pay-to-rank, no hidden promotion',
              'Nobody can buy visibility in a crop discussion. Any sponsorship would be labelled plainly.',
            ],
            [
              'Privacy by default',
              'District-level location only. No exact coordinates, no public phone numbers, GPS stripped from photos.',
            ],
            [
              'Built for an open future',
              'Public knowledge should be citable and exportable, so this does not become another closed silo.',
            ],
          ].map(([title, body], index) => (
            <div key={title} className="card card-pad rise" style={{ animationDelay: `${index * 45}ms` }}>
              <h4>{title}</h4>
              <p className="small muted" style={{ margin: '8px 0 0' }}>
                {body}
              </p>
            </div>
          ))}
        </div>
      </section>

      <section style={{ marginBottom: 48 }} id="evidence">
        <SectionHead
          title="Evidence labels"
          sub="The single most important thing on any post or card. Popularity never changes a label — only evidence does."
        />
        <div className="card card-pad stack">
          {Object.entries(EVIDENCE).map(([key, info]) => (
            <div key={key} className="row" style={{ gap: 16, alignItems: 'flex-start' }}>
              <span style={{ flexShrink: 0, minWidth: 160 }}>
                <EvidenceBadge level={key} />
              </span>
              <p className="small muted" style={{ margin: 0 }}>
                {info.desc}
              </p>
            </div>
          ))}
        </div>
      </section>

      <section style={{ marginBottom: 48 }} id="types">
        <SectionHead
          title="Kinds of post"
          sub="There is no generic post. The type decides the template, how it is searched, and whether it can become a card."
        />
        <div className="grid cols-4">
          {Object.entries(POST_TYPES).map(([key, info]) => (
            <div key={key} className="panel">
              <h4>{info.label}</h4>
              <p className="tiny muted" style={{ margin: '6px 0 0' }}>
                {info.desc}
              </p>
            </div>
          ))}
        </div>
      </section>

      <section style={{ marginBottom: 48 }} id="domains">
        <SectionHead
          title="Every domain, every role"
          sub="Agriculture here means land, water and food in the widest sense — and everyone who works with them, whatever their role or title."
        />
        <div className="card card-pad">
          <div className="row-wrap" style={{ gap: 8 }}>
            {DOMAINS.map((d) => (
              <span key={d} className="chip">
                {d}
              </span>
            ))}
          </div>
        </div>
      </section>

      <section className="read" style={{ marginBottom: 48 }} id="privacy">
        <SectionHead title="Privacy and location" />
        <p>
          Location is collected and shown at <span className="strong">district level only</span>.
          There is no field in the system for an exact farm location, and photographs have their
          EXIF metadata — including GPS coordinates — stripped during upload compression.
        </p>
        <p>
          A phone number is used to sign in and is never displayed on a profile, post or comment.
          Land records, identity documents and financial details are not collected at all. You
          may use a pseudonym; what stays attached to you is your contribution history.
        </p>
        <p className="small muted">
          A production deployment would also carry the data-protection rights required under
          India&rsquo;s DPDP framework: access, correction and deletion of your personal data on
          request.
        </p>
      </section>

      <section className="read" style={{ marginBottom: 48 }} id="rules">
        <SectionHead title="Content policy" />
        <p>Content is removed when it is:</p>
        <ul>
          <li>Misleading or unsafe, particularly where it could cost someone a crop or an animal.</li>
          <li>Product promotion disguised as experience, or any undisclosed commercial interest.</li>
          <li>A scam, a fraud attempt, or an impersonation of a person or organisation.</li>
          <li>Abusive, harassing, or political and communal content unrelated to agriculture.</li>
        </ul>
        <p>
          Describing an input you used on your own land is welcome. Prescribing a chemical for
          someone else&rsquo;s field is not — for anything urgent, the right answer is your local
          KVK or agriculture officer. The{' '}
          <Link to="/moderation">moderation queue</Link> is open for anyone to read.
        </p>
      </section>

      <section className="read" style={{ marginBottom: 48 }} id="grievance">
        <SectionHead title="Grievance officer" />
        <p className="small muted">
          A platform hosting user content in India must publish a grievance contact and a
          takedown process under the IT Intermediary Rules. In this demonstration build the
          contact below is a placeholder; a real deployment would name a person, publish a
          response-time commitment, and keep an auditable record of every request.
        </p>
        <div className="panel">
          <dl className="kv" style={{ gridTemplateColumns: '150px minmax(0,1fr)' }}>
            <dt>Grievance officer</dt>
            <dd>To be appointed before public launch</dd>
            <dt>Contact</dt>
            <dd className="mono">grievance@example.invalid</dd>
            <dt>Response commitment</dt>
            <dd>Acknowledge within 24 hours, resolve within 15 days</dd>
          </dl>
        </div>
      </section>

      <section className="read" id="open">
        <SectionHead title="Open knowledge" />
        <p>
          If the purpose is to serve future generations, the knowledge cannot be locked in. Public
          knowledge cards are designed to be citable and exportable, with contributor attribution
          and subject to the privacy rules above. Private details never form part of any export.
        </p>
        <p className="small muted">
          This is a demonstration build: authentication is in demo mode, the data is seeded pilot
          content, and nothing here constitutes official agricultural advice. Photographs are
          from Unsplash.
        </p>
      </section>
    </div>
  )
}
