export interface LoginRequest {
  email: string;
  password: string;
}

export interface AuthResponse {
  accessToken: string;
  id?: number;
  email?: string;
  fullname?: string;
  roles?: string[];
}

export interface MeResponse {
  [key: string]: any;
}
