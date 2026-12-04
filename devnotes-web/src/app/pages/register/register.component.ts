import { Component, DestroyRef, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormBuilder, ReactiveFormsModule, Validators, AbstractControl, ValidationErrors } from '@angular/forms';
import { Router, RouterModule } from '@angular/router';
import { finalize } from 'rxjs/operators';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { AuthService } from '../../auth/auth.service';
import { HANDLE_PATTERN, HANDLE_RULES, suggestHandle } from '../../utils/handle';

type RegisterForm = {
  username: string;
  handle: string;
  email: string;
  password: string;
  passwordConfirm: string;
};

function passwordMatchValidator(group: AbstractControl): ValidationErrors | null {
  const password = group.get('password')?.value;
  const confirm = group.get('passwordConfirm')?.value;
  if (!password || !confirm) return null;
  return password === confirm ? null : { passwordMismatch: true };
}

import { LogoComponent } from '../../shared/logo/logo.component';
import { IconComponent } from '../../shared/icon/icon.component';
import { listenForEmailConfirmed } from '../../utils/email-confirm-channel';

@Component({
  selector: 'app-register',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule, RouterModule, LogoComponent, IconComponent],
  templateUrl: './register.component.html',
  styleUrl: '../../shared/auth-form.css',
})
export class RegisterComponent {
  private destroyRef = inject(DestroyRef);

  loading = false;
  serverError = '';
  /** Dopo l'invio: l'indirizzo a cui è partito il link di conferma. */
  sentTo = '';
  submitted = false;

  showPwd = false;
  showPwdConfirm = false;

  private fb = inject(FormBuilder);
  private auth = inject(AuthService);
  private router = inject(Router);

  readonly handleRules = HANDLE_RULES;

  form = this.fb.nonNullable.group({
    username: ['', [Validators.required, Validators.minLength(3)]],
    handle: ['', [Validators.required, Validators.pattern(HANDLE_PATTERN)]],
    email: ['', [Validators.required, Validators.email]],
    password: ['', [Validators.required, Validators.minLength(8), Validators.maxLength(72)]],
    passwordConfirm: ['', [Validators.required]],
  }, { validators: passwordMatchValidator });

  /** Finché l'utente non scrive l'handle a mano, lo proponiamo dal nome. */
  private handleEditedByUser = false;

  constructor() {
    this.form.controls.username.valueChanges
      .pipe(takeUntilDestroyed())
      .subscribe((name) => {
        if (!this.handleEditedByUser) {
          this.form.controls.handle.setValue(suggestHandle(name));
        }
      });
  }

  onHandleTyped(): void {
    this.handleEditedByUser = true;
    // Gli handle sono in minuscolo: lo correggiamo mentre si scrive.
    const c = this.form.controls.handle;
    const lower = c.value.toLowerCase();
    if (lower !== c.value) c.setValue(lower);
  }

  isInvalid(name: keyof RegisterForm): boolean {
    const c = this.form.controls[name];
    return c.invalid && (c.touched || this.submitted);
  }

  showError(name: keyof RegisterForm, errorKey: string): boolean {
    const c = this.form.controls[name];
    return c.hasError(errorKey) && (c.touched || this.submitted);
  }

  onSubmit(): void {
    this.submitted = true;
    this.serverError = '';

    if (this.form.invalid || this.loading) return;

    this.loading = true;

    const { username, handle, email, password } = this.form.getRawValue();

    this.auth
      .register({ username: username.trim(), handle, email, password })
      .pipe(
        takeUntilDestroyed(this.destroyRef),
        finalize(() => (this.loading = false))
      )
      .subscribe({
        next: () => {
          // Risposta uguale che l'email fosse nuova o già iscritta: si chiede di controllare la posta.
          this.sentTo = email;
          // se il link viene aperto in un'altra scheda, questa passa da sola al login
          const stop = listenForEmailConfirmed(() =>
            this.router.navigate(['/login'], { queryParams: { emailConfirmed: '1' } }),
          );
          this.destroyRef.onDestroy(stop);
        },
        error: (err) => {
          // Es. "Handle già in uso, scegline un altro" o troppe registrazioni dalla stessa rete
          this.serverError = err?.error?.message || 'Errore durante la registrazione';
        },
      });
  }
}