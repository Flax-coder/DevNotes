import { ChangeDetectionStrategy, Component, DestroyRef, inject, signal } from '@angular/core';
import { AbstractControl, FormBuilder, ReactiveFormsModule, ValidationErrors, Validators } from '@angular/forms';
import { ActivatedRoute, Router, RouterModule } from '@angular/router';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { finalize } from 'rxjs/operators';
import { AuthService } from '../../auth/auth.service';
import { LogoComponent } from '../../shared/logo/logo.component';
import { announcePasswordReset } from '../../utils/password-reset-channel';

function passwordMatchValidator(group: AbstractControl): ValidationErrors | null {
  const password = group.get('password')?.value;
  const confirm = group.get('passwordConfirm')?.value;
  return password === confirm ? null : { passwordMismatch: true };
}

/** Scelta della nuova password, aperta dal link ricevuto per email (/reimposta-password?token=...). */
@Component({
  selector: 'app-reset-password',
  standalone: true,
  imports: [ReactiveFormsModule, RouterModule, LogoComponent],
  templateUrl: './reset-password.component.html',
  styleUrl: '../../shared/auth-form.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ResetPasswordComponent {
  private auth = inject(AuthService);
  private router = inject(Router);
  private destroyRef = inject(DestroyRef);

  /** Il token del link; vuoto se la pagina è stata aperta senza (link copiato male). */
  readonly token = inject(ActivatedRoute).snapshot.queryParamMap.get('token')?.trim() ?? '';

  readonly loading = signal(false);
  readonly serverError = signal('');
  readonly submitted = signal(false);
  readonly showPwd = signal(false);
  readonly showPwdConfirm = signal(false);

  readonly form = inject(FormBuilder).nonNullable.group(
    {
      password: ['', [Validators.required, Validators.minLength(8), Validators.maxLength(100)]],
      passwordConfirm: ['', [Validators.required]],
    },
    { validators: passwordMatchValidator },
  );

  isInvalid(name: 'password' | 'passwordConfirm'): boolean {
    const c = this.form.controls[name];
    return c.invalid && (c.touched || this.submitted());
  }

  showError(name: 'password' | 'passwordConfirm', errorKey: string): boolean {
    const c = this.form.controls[name];
    return c.hasError(errorKey) && (c.touched || this.submitted());
  }

  onSubmit(): void {
    this.submitted.set(true);
    this.serverError.set('');
    if (this.form.invalid || this.loading() || !this.token) return;

    this.loading.set(true);
    this.auth
      .resetPassword(this.token, this.form.getRawValue().password)
      .pipe(
        takeUntilDestroyed(this.destroyRef),
        finalize(() => this.loading.set(false)),
      )
      .subscribe({
        next: () => {
          announcePasswordReset();   // la scheda rimasta su "Password dimenticata" va al login
          this.router.navigate(['/login'], { queryParams: { passwordReset: '1' } });
        },
        error: (err) => this.serverError.set(err?.error?.message || 'Non è stato possibile cambiare la password, riprova.'),
      });
  }
}
