import { ChangeDetectionStrategy, Component, DestroyRef, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute, Router, RouterModule } from '@angular/router';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { finalize } from 'rxjs/operators';
import { AuthService } from '../../auth/auth.service';
import { LogoComponent } from '../../shared/logo/logo.component';
import { listenForPasswordReset } from '../../utils/password-reset-channel';

/** Richiesta del link per reimpostare la password. Il messaggio finale è lo stesso che l'email esista o no. */
@Component({
  selector: 'app-forgot-password',
  standalone: true,
  imports: [ReactiveFormsModule, RouterModule, LogoComponent],
  templateUrl: './forgot-password.component.html',
  styleUrl: '../../shared/auth-form.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ForgotPasswordComponent {
  private auth = inject(AuthService);
  private destroyRef = inject(DestroyRef);

  readonly loading = signal(false);
  readonly sent = signal(false);
  readonly serverError = signal('');
  readonly submitted = signal(false);

  readonly form = inject(FormBuilder).nonNullable.group({
    email: ['', [Validators.required, Validators.email]],
  });

  constructor() {
    // Dal login arriva già l'email scritta, se c'era.
    const email = inject(ActivatedRoute).snapshot.queryParamMap.get('email');
    if (email) this.form.controls.email.setValue(email);

    // Se la password viene cambiata dal link (in un'altra scheda), questa scheda passa al login.
    const router = inject(Router);
    const stop = listenForPasswordReset(() =>
      router.navigate(['/login'], { queryParams: { passwordReset: '1' } }),
    );
    this.destroyRef.onDestroy(stop);
  }

  showError(errorKey: string): boolean {
    const c = this.form.controls.email;
    return c.hasError(errorKey) && (c.touched || this.submitted());
  }

  onSubmit(): void {
    this.submitted.set(true);
    this.serverError.set('');
    if (this.form.invalid || this.loading()) return;

    this.loading.set(true);
    this.auth
      .forgotPassword(this.form.getRawValue().email.trim())
      .pipe(
        takeUntilDestroyed(this.destroyRef),
        finalize(() => this.loading.set(false)),
      )
      .subscribe({
        next: () => this.sent.set(true),
        error: (err) => this.serverError.set(err?.error?.message || 'Non è stato possibile inviare la richiesta, riprova.'),
      });
  }
}
