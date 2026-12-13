/// <reference types="vite/client" />

interface ImportMetaEnv {
  /** Where the API lives. Empty means "the same server that served this page". */
  readonly VITE_API_BASE_URL?: string
}

interface ImportMeta {
  readonly env: ImportMetaEnv
}
