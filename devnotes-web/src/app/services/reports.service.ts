import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../environments/environment';

export type ReportTargetType = 'ARTICLE' | 'COMMENT';
export type ReportReason = 'SPAM' | 'OFFENSIVE' | 'PERSONAL_DATA' | 'SECRET' | 'MISLEADING' | 'OTHER';
export type ReportAction = 'DISMISS' | 'HIDE' | 'DELETE';

/** I motivi, nell'ordine in cui compaiono nella finestra "Segnala". */
export const REPORT_REASONS: { value: ReportReason; label: string }[] = [
  { value: 'SPAM', label: 'Spam o pubblicità' },
  { value: 'OFFENSIVE', label: 'Offensivo o molesto' },
  { value: 'PERSONAL_DATA', label: 'Dati personali di altre persone' },
  { value: 'SECRET', label: 'Contiene password, chiavi o altri segreti' },
  { value: 'MISLEADING', label: 'Informazioni sbagliate o pericolose' },
  { value: 'OTHER', label: 'Altro' },
];

/** Per i moderatori: un contenuto segnalato con le sue segnalazioni aperte (chi ha segnalato non compare). */
export type ReportGroup = {
  type: ReportTargetType;
  targetId: number;
  articleId: number;
  articleTitle: string;
  excerpt: string | null;
  authorName: string | null;
  authorHandle: string | null;
  count: number;
  reasons: { reason: ReportReason; label: string; count: number }[];
  notes: string[];
  firstReportedAt: string;
  lastReportedAt: string;
};

@Injectable({ providedIn: 'root' })
export class ReportsService {
  private http = inject(HttpClient);
  private base = environment.apiBaseUrl;

  report(type: ReportTargetType, targetId: number, reason: ReportReason, note: string): Observable<{ alreadyReported: boolean }> {
    return this.http.post<{ alreadyReported: boolean }>(`${this.base}/api/reports`, {
      type, targetId, reason, note: note.trim() || null,
    });
  }

  open(): Observable<ReportGroup[]> {
    return this.http.get<ReportGroup[]>(`${this.base}/api/moderation/reports`);
  }

  resolve(type: ReportTargetType, targetId: number, action: ReportAction): Observable<unknown> {
    return this.http.post(`${this.base}/api/moderation/reports/resolve`, { type, targetId, action });
  }
}
