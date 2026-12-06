# `service/storage/` — uploaded files

`FileStorageService` validates and names uploads, then hands them to a `BlobStore`, chosen by
`APP_STORAGE_TYPE`:

| Type | Class | Where |
|------|-------|-------|
| `local` (default) | `LocalBlobStore` | disk, under `APP_STORAGE_ROOT` (default `./data/storage`) |
| `supabase` | `SupabaseBlobStore` | private Supabase Storage bucket `APP_STORAGE_BUCKET` (default `vignette-media`), via `SUPABASE_URL` + `SUPABASE_SERVICE_ROLE_KEY`; the bucket is created at startup |

Use `supabase` on any host whose disk is wiped on restart (Render). The secret key stays on the
server: files are streamed through the API, which checks access. Paths are identical in both
modes, so `scripts/upload_storage_to_supabase.py` can copy a local folder to the bucket.

Path layout:

```text
thumbnails/scenario-<id>/<ab>/<cd>/<sha256>.<ext>
audios/scenario-<id>/thumbnail-<id>/…   (scene audio)
audios/scenario-<id>/background/…       (background audio)
```

- Files are **content-addressed** (named by their SHA-256), so the same file is stored once.
- Only known image and audio types are accepted. **SVG** is accepted for scene images only and is
  cleaned by `util/SvgSanitizer` before being stored. Plain XML is refused.
- Paths are resolved inside the root only (no `../`).
- `deleteAfterCommit` removes a file only if the database transaction succeeds.

`StoredFile` describes a saved file; `MediaContent` is what controllers stream back.
Files are not in the database: back up `APP_STORAGE_ROOT` (or the bucket) separately.
