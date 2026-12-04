import { ChangeDetectionStrategy, Component, DestroyRef, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { ActivatedRoute, Router, RouterModule } from '@angular/router';

import { AuthService } from '../../auth/auth.service';
import { LogoComponent } from '../../shared/logo/logo.component';
import { announceEmailConfirmed } from '../../utils/email-confirm-channel';

/**
 * Aperta dal link nell'email (/conferma-email?token=...): attiva l'account appena registrato
 * oppure applica la nuova email scelta nel profilo, poi porta al login.
 */
@Component({
  selector: 'app-confirm-email',
  standalone: true,
  imports: [RouterModule, LogoComponent],
  templateUrl: './confirm-email.component.html',
  styleUrl: '../../shared/auth-form.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ConfirmEmailComponent {
  private auth = inject(AuthService);
  private router = inject(Router);

  readonly token = inject(ActivatedRoute).snapshot.queryParamMap.get('token')?.trim() ?? '';
  readonly error = signal('');

  constructor() {
    if (!this.token) {
      this.error.set("Questo link non è completo: aprilo di nuovo dall'email.");
      return;
    }
    this.auth
      .confirmEmail(this.token)
      .pipe(takeUntilDestroyed(inject(DestroyRef)))
      .subscribe({
        next: (res) => {
          if (res.result === 'EMAIL_CHANGED') {
            // la sessione aperta usa la vecchia email: si rientra con quella nuova
            this.auth.logout();
            this.router.navigate(['/login'], { queryParams: { emailChanged: '1' }, replaceUrl: true });
          } else {
            announceEmailConfirmed();   // la scheda rimasta su "Controlla la tua email" va al login
            this.router.navigate(['/login'], { queryParams: { emailConfirmed: '1' }, replaceUrl: true });
          }
        },
        error: (err) => this.error.set(err?.error?.message || 'Non è stato possibile confermare l\'email, riprova.'),
      });
  }
}
