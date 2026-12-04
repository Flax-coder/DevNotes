import { Component, inject, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterModule } from '@angular/router';
import { ArticlesService, ArticleStatus } from '../../services/articles.service';
import { ArticleApiDto } from '../../models/article-api';
import { IconComponent } from '../../shared/icon/icon.component';
import { timeAgo } from '../../utils/time';
import { NoteTypeBadgeComponent } from '../../shared/note-type-badge/note-type-badge.component';
import { ReportAction, ReportGroup, ReportsService } from '../../services/reports.service';

type Tab = 'REPORTS' | ArticleStatus;

/**
 * Moderazione a posteriori (MODERATOR / ADMIN): gli articoli escono subito.
 * Qui si gestiscono le segnalazioni e si nascondono o ripristinano le note.
 */
@Component({
  selector: 'app-moderation',
  standalone: true,
  imports: [CommonModule, RouterModule, IconComponent, NoteTypeBadgeComponent],
  templateUrl: './moderation.component.html',
  styles: [`
    .report-row { align-items: flex-start; }
    .report-row__kind {
      display: inline-flex; align-items: center; gap: 6px; margin-bottom: 4px;
      color: var(--danger); font-size: 0.78rem; font-weight: 600;
    }
    .report-row__excerpt {
      margin: 6px 0 0; padding: 6px 10px; border-left: 3px solid var(--border);
      background: var(--card-2); border-radius: var(--radius-sm); font-size: 0.86rem; overflow-wrap: anywhere;
    }
    .report-row__reason {
      padding: 1px 8px; border: 1px solid var(--border); border-radius: 999px; font-size: 0.76rem;
    }
    .report-row__note { margin: 6px 0 0; color: var(--muted); font-size: 0.84rem; font-style: italic; overflow-wrap: anywhere; }
  `],
})
export class ModerationComponent implements OnInit {
  private articles = inject(ArticlesService);
  private reportsService = inject(ReportsService);

  /** Scheda attiva: segnalazioni, articoli pubblicati (da eventualmente nascondere) o nascosti (da ripristinare). */
  tab: Tab = 'REPORTS';

  reports: ReportGroup[] = [];
  /** Contenuti segnalati su cui è in corso un'azione ("ARTICLE-12", "COMMENT-5"). */
  busyReports = new Set<string>();

  loading = false;
  error = '';
  items: ArticleApiDto[] = [];
  /** id degli articoli su cui è in corso un'azione (per disabilitare i pulsanti). */
  busy = new Set<number>();

  ngOnInit(): void {
    this.load();
  }

  showTab(tab: Tab): void {
    if (this.tab === tab) return;
    this.tab = tab;
    this.load();
  }

  load(): void {
    this.loading = true;
    this.error = '';
    this.items = [];
    this.reports = [];

    if (this.tab === 'REPORTS') {
      this.reportsService.open().subscribe({
        next: (res) => {
          this.reports = res ?? [];
          this.loading = false;
        },
        error: () => {
          this.error = 'Errore nel caricamento delle segnalazioni';
          this.loading = false;
        },
      });
      return;
    }

    this.articles.getForModeration(this.tab).subscribe({
      next: (res) => {
        this.items = res ?? [];
        this.loading = false;
      },
      error: () => {
        this.error = 'Errore nel caricamento degli articoli';
        this.loading = false;
      },
    });
  }

  when(date: string | null | undefined): string {
    return timeAgo(date);
  }

  reportKey(r: ReportGroup): string {
    return `${r.type}-${r.targetId}`;
  }

  /** Decisione su un contenuto segnalato; se va a buon fine sparisce dall'elenco. */
  resolve(r: ReportGroup, action: ReportAction): void {
    if (action === 'DELETE' && !confirm('Eliminare definitivamente questo commento?')) return;
    const key = this.reportKey(r);
    this.busyReports.add(key);
    this.error = '';
    this.reportsService.resolve(r.type, r.targetId, action).subscribe({
      next: () => {
        this.reports = this.reports.filter((x) => this.reportKey(x) !== key);
        this.busyReports.delete(key);
      },
      error: (err) => {
        this.error = err?.error?.message || 'Errore: segnalazione non gestita';
        this.busyReports.delete(key);
      },
    });
  }

  hide(id: number): void {
    this.run(id, this.articles.hide(id), 'Errore: articolo non nascosto');
  }

  restore(id: number): void {
    this.run(id, this.articles.restore(id), 'Errore: articolo non ripristinato');
  }

  /** Esegue l'azione e, se va a buon fine, toglie l'articolo dalla scheda corrente. */
  private run(id: number, action: ReturnType<ArticlesService['hide']>, errorMessage: string): void {
    this.busy.add(id);
    this.error = '';

    action.subscribe({
      next: () => {
        this.items = this.items.filter((a) => a.id !== id);
        this.busy.delete(id);
      },
      error: (err) => {
        this.error = err?.error?.message || errorMessage;
        this.busy.delete(id);
      },
    });
  }
}
