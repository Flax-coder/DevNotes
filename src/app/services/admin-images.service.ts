import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { environment } from '../../environments/environment';
import { Observable } from 'rxjs';
import { ImageApiDto } from '../models/image-api';

@Injectable({ providedIn: 'root' })
export class AdminImagesService {
  private base = `${environment.apiBaseUrl}/api`;

  constructor(private http: HttpClient) {}

  getByArticle(articleId: number): Observable<ImageApiDto[]> {
    return this.http.get<ImageApiDto[]>(`${this.base}/articles/${articleId}/images`);
    // se il tuo endpoint è diverso: cambia qui (es: `${this.base}/images/article/${articleId}`)
  }

  deleteImage(imageId: number) {
    return this.http.delete(`${this.base}/images/${imageId}`);
  }
}