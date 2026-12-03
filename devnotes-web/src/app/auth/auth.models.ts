export interface LoginRequest {
  email: string;
  password: string;
}

export interface AuthResponse {
  token: string;
  id?: number;
  email?: string;
  fullname?: string;
  /** Handle pubblico, per il link al proprio profilo (/u/{handle}). */
  handle?: string;
  /** URL della foto profilo ("" se non c'è). */
  avatarUrl?: string;
  roles?: string[];
}

export interface MeResponse {
  [key: string]: any;
}
