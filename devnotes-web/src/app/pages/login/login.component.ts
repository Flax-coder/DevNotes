import { Component, DestroyRef, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { ReactiveFormsModule, FormBuilder, Validators } from '@angular/forms';
import { ActivatedRoute, Router, RouterModule } from '@angular/router';
import { finalize } from 'rxjs/operators';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { AuthService } from '../../auth/auth.service';

type LoginForm = {
  email: string;
  password: string;
};

import { LogoComponent } from '../../shared/logo/logo.component';

@Component({
  selector: 'app-login',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule, RouterModule, LogoComponent],
  templateUrl: './login.component.html',
  styleUrl: '../../shared/auth-form.css',
})
export class LoginComponent {
  private destroyRef = inject(DestroyRef);

  loading = false;
  serverError = '';
  submitted = false;
  showPwd = false;
  success = '';
  /** Password giusta ma email non ancora confermata: si offre di rimandare il link. */
  notVerified = false;
  resending = false;

  private fb = inject(FormBuilder);
  private auth = inject(AuthService);
  private router = inject(Router);
  private route = inject(ActivatedRoute);

  form = this.fb.nonNullable.group({
    email: ['', [Validators.required, Validators.email]],
    password: ['', [Validators.required]],   // al login nessuna regola di lunghezza: decide il server
  });

 constructor() {
    this.route.queryParamMap.subscribe((p) => {
      if (p.get('emailConfirmed') === '1') {
        this.success = 'Email confermata, il tuo account è attivo! Ora puoi accedere.';
      }
      if (p.get('emailChanged') === '1') {
        this.success = 'Email aggiornata. Accedi con la nuova email.';
      }
      if (p.get('passwordReset') === '1') {
        this.success = 'Password aggiornata. Accedi con la nuova password.';
      }
      if (p.get('signedOutEverywhere') === '1') {
        this.success = 'Hai chiuso le sessioni su tutti i dispositivi. Accedi di nuovo per continuare.';
      }
      if (p.get('expired') === '1') {
        this.success = 'La sessione è scaduta: accedi di nuovo per continuare.';
      }
    });
  }

  isInvalid(name: keyof LoginForm): boolean {
    const c = this.form.controls[name];
    return c.invalid && (c.touched || this.submitted);
  }

  showError(name: keyof LoginForm, errorKey: string): boolean {
    const c = this.form.controls[name];
    return c.hasError(errorKey) && (c.touched || this.submitted);
  }

  onSubmit(): void {
    this.submitted = true;
    this.serverError = '';
    this.notVerified = false;

    if (this.form.invalid || this.loading) return;

    this.loading = true;

    const payload: LoginForm = this.form.getRawValue();

    this.auth
      .login(payload)
      .pipe(
        takeUntilDestroyed(this.destroyRef),
        finalize(() => (this.loading = false))
      )
      .subscribe({
        next: () => this.router.navigateByUrl('/'),
        error: (err) => {
          if (err?.status === 401) this.serverError = 'Credenziali errate';
          else if (err?.status === 403 && err?.error?.code === 'EMAIL_NOT_VERIFIED') {
            this.notVerified = true;
            this.serverError = err.error.message;
          }
          // 429: troppi tentativi, il messaggio del server dice tra quanti minuti riprovare
          else if (err?.status === 429) this.serverError = err?.error?.message || 'Troppi tentativi: riprova più tardi';
          else this.serverError = 'Errore durante il login';
        },
      });
  }

  resendConfirmation(): void {
    if (this.resending) return;
    this.resending = true;
    this.auth
      .resendConfirmation(this.form.controls.email.value)
      .pipe(
        takeUntilDestroyed(this.destroyRef),
        finalize(() => (this.resending = false)),
      )
      .subscribe({
        next: () => {
          this.notVerified = false;
          this.serverError = '';
          this.success = 'Ti abbiamo mandato un nuovo link: controlla la posta (anche lo spam).';
        },
        error: (err) => (this.serverError = err?.error?.message || 'Non è stato possibile inviare il link, riprova.'),
      });
  }
}