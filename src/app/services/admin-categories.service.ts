import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { environment } from '../../environments/environment';
import { Observable } from 'rxjs';

export type CategoryDto = {
  id: number;
  name: string;
  slug?: string;
  createdAt?: string;
};

export type CreateCategoryRequest = {
  name: string;
};

export type UpdateCategoryRequest = {
  name: string;
};

@Injectable({ providedIn: 'root' })
export class AdminCategoriesService {
  private baseUrl = `${environment.apiBaseUrl}/api/admin/categories`;

  constructor(private http: HttpClient) {}

  getCategories(): Observable<CategoryDto[]> {
    return this.http.get<CategoryDto[]>(this.baseUrl);
  }

  getCategoryById(id: number): Observable<CategoryDto> {
    return this.http.get<CategoryDto>(`${this.baseUrl}/${id}`);
  }

  createCategory(name: string): Observable<CategoryDto> {
    const payload: CreateCategoryRequest = { name };
    return this.http.post<CategoryDto>(this.baseUrl, payload);
  }

  updateCategory(id: number, name: string): Observable<CategoryDto> {
    const payload: UpdateCategoryRequest = { name };
    return this.http.put<CategoryDto>(`${this.baseUrl}/${id}`, payload);
  }

  deleteCategory(id: number): Observable<void> {
    return this.http.delete<void>(`${this.baseUrl}/${id}`);
  }
}