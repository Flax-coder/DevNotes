import { ChangeDetectionStrategy, Component, ElementRef, inject, input, signal, viewChild } from '@angular/core';
import { FormsModule } from '@angular/forms';

import { IconComponent } from '../icon/icon.component';
import { REPORT_REASONS, ReportReason, ReportsService, ReportTargetType } from '../../services/reports.service';

/**
 * "Segnala" per una nota o un commento: apre una finestra con il motivo e una nota facoltativa.
 * Va mostrato solo a chi ha fatto il login e non sui propri contenuti (lo controlla anche il server).
 */
@Component({
  selector: 'app-report-button',
  standalone: true,
  imports: [FormsModule, IconComponent],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './report-button.component.html',
  styleUrl: './report-button.component.css',
})
export class ReportButtonComponent {
  private reports = inject(ReportsService);

  readonly type = input.required<ReportTargetType>();
  readonly targetId = input.required<number>();
  /** "compact": solo testo piccolo (nei commenti); altrimenti pulsante come le altre azioni. */
  readonly compact = input(false);

  readonly reasons = REPORT_REASONS;
  readonly dialog = viewChild.required<ElementRef<HTMLDialogElement>>('dialog');

  reason: ReportReason | null = null;
  note = '';
  readonly sending = signal(false);
  readonly error = signal('');
  /** Messaggio finale dopo l'invio (la finestra resta aperta per mostrarlo). */
  readonly done = signal('');

  open(): void {
    this.reason = null;
    this.note = '';
    this.error.set('');
    this.done.set('');
    this.dialog().nativeElement.showModal();
  }

  close(): void {
    this.dialog().nativeElement.close();
  }

  send(): void {
    if (!this.reason || this.sending()) return;
    if (this.reason === 'OTHER' && !this.note.trim()) {
      this.error.set('Spiega brevemente il motivo.');
      return;
    }
    this.sending.set(true);
    this.error.set('');
    this.reports.report(this.type(), this.targetId(), this.reason, this.note).subscribe({
      next: (res) => {
        this.sending.set(false);
        this.done.set(res.alreadyReported
          ? 'Avevi già segnalato questo contenuto: i moderatori lo stanno valutando.'
          : 'Grazie: la segnalazione è arrivata ai moderatori.');
      },
      error: (err) => {
        this.sending.set(false);
        this.error.set(err?.error?.message || 'Non è stato possibile inviare la segnalazione, riprova.');
      },
    });
  }
}
