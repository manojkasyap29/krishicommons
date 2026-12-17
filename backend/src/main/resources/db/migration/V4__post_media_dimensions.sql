-- ============================================================================
-- V4 — image dimensions and thumbnail on posts.
--
-- Why this exists: the feed cannot reserve space for a photograph it has not
-- downloaded yet, so every image that arrives pushes the rest of the feed down.
-- On a phone that means the thing you were about to tap moves out from under
-- your thumb. The media worker already measures every image it processes — the
-- numbers simply never reached the API.
--
-- thumb_url is the 480px version the worker already writes and the feed never
-- used: it loads in a few kilobytes and stands in for the full image while that
-- downloads, which is the difference between a blank space and something
-- recognisable on a slow connection.
--
-- All three are nullable. A post with no image has none, and a post whose image
-- came from somewhere the worker did not measure keeps working — the client
-- falls back to a default aspect ratio rather than breaking.
-- ============================================================================

ALTER TABLE posts
    ADD COLUMN image_width  INTEGER,
    ADD COLUMN image_height INTEGER,
    ADD COLUMN thumb_url    VARCHAR(500);
