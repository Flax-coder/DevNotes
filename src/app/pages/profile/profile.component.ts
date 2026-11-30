import { CommonModule } from '@angular/common';
import { Component, OnInit } from '@angular/core';
import { FormBuilder, FormGroup, FormsModule, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';

import { ProfileService } from '../../services/profile.service';
import { HANDLE_PATTERN, HANDLE_RULES } from '../../utils/handle';
import { AuthService } from '../../auth/auth.service';

type MeDto = {
  username: string;
  handle?: string;
  email: string;
  bio?: string;
  avatarUrl?: string;
  roleTitle?: string;
  githubUrl?: string;
  linkedinUrl?: string;
  portfolioUrl?: string;
  articlesCount?: number;
  likesReceivedCount?: number;
  commentsReceivedCount?: number;
};

@Component({
  selector: 'app-profile',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule, FormsModule, RouterLink],
  templateUrl: './profile.component.html',
  styleUrl: './profile.component.css'
})
export class ProfileComponent implements OnInit {
  loading = false;
  saving = false;
  deleting = false;
  articlesCount = 0;
  likesReceivedCount = 0;
  commentsReceivedCount = 0;

  error: string | null = null;
  success: string | null = null;

  /** Email con cui è stato caricato il profilo: serve per capire se l'utente la sta cambiando. */
  private originalEmail = '';

  readonly handleRules = HANDLE_RULES;

  /** Conferma eliminazione account (al posto del confirm() del browser). */
  confirmingDelete = false;
  deletePassword = '';
  deleteError: string | null = null;

  form: FormGroup;

  constructor(
    private fb: FormBuilder,
    private profile: ProfileService,
    public auth: AuthService,
    private router: Router
  ) {
    this.form = this.fb.group({
      username: ['', [Validators.required, Validators.maxLength(100)]],
      handle: ['', [Validators.required, Validators.pattern(HANDLE_PATTERN)]],
      email: ['', [Validators.required, Validators.email, Validators.maxLength(100)]],
      password: ['', [Validators.minLength(8)]],
      currentPassword: [''],

      bio: ['', [Validators.maxLength(500)]],
      avatarUrl: [''],
      roleTitle: ['', [Validators.maxLength(100)]],
      githubUrl: [''],
      linkedinUrl: [''],
      portfolioUrl: [''],
    });
  }

  ngOnInit(): void {
    this.loadMe();
  }

  private loadMe(): void {
    this.error = null;
    this.success = null;
    this.loading = true;

    this.profile.me().subscribe({
      next: (me: MeDto) => {
        this.form.patchValue({
          username: me.username ?? '',
          handle: me.handle ?? '',
          email: me.email ?? '',
          password: '',
          currentPassword: '',

          bio: me.bio ?? '',
          avatarUrl: me.avatarUrl ?? '',
          roleTitle: me.roleTitle ?? '',
          githubUrl: me.githubUrl ?? '',
          linkedinUrl: me.linkedinUrl ?? '',
          portfolioUrl: me.portfolioUrl ?? '',
        });
        this.originalEmail = me.email ?? '';
        this.articlesCount = me.articlesCount ?? 0;
        this.likesReceivedCount = me.likesReceivedCount ?? 0;
        this.commentsReceivedCount = me.commentsReceivedCount ?? 0;
        this.loading = false;
      },
      error: () => {
        this.error = 'Impossibile caricare il profilo.';
        this.loading = false;
      },
    });
  }

  save(): void {
    this.error = null;
    this.success = null;

    if (this.form.invalid) {
      this.form.markAllAsTouched();
      this.error = 'Controlla i campi evidenziati.';
      return;
    }

    const raw = this.form.getRawValue() as {
      username: string;
      handle: string;
      email: string;
      password?: string;
      currentPassword?: string;
      bio?: string;
      avatarUrl?: string;
      roleTitle?: string;
      githubUrl?: string;
      linkedinUrl?: string;
      portfolioUrl?: string;
    };

    const password = raw.password?.trim();
    const currentPassword = raw.currentPassword ?? '';

    // Email e password sono credenziali: per cambiarle serve quella attuale.
    if (this.changesCredentials() && !currentPassword) {
      this.error = 'Per cambiare email o password inserisci la password attuale.';
      return;
    }

    this.saving = true;

    const payload: any = {
      username: raw.username?.trim(),
      handle: raw.handle?.trim().toLowerCase(),
      email: raw.email?.trim(),
      bio: raw.bio?.trim(),
      avatarUrl: raw.avatarUrl?.trim(),
      roleTitle: raw.roleTitle?.trim(),
      githubUrl: raw.githubUrl?.trim(),
      linkedinUrl: raw.linkedinUrl?.trim(),
      portfolioUrl: raw.portfolioUrl?.trim(),
      ...(password ? { password } : {}),
      ...(currentPassword ? { currentPassword } : {}),
    };

    this.profile.update(payload).subscribe({
      next: (res) => {
        this.saving = false;

        // Email cambiata: il token si basa sulla vecchia email, va rifatto il login.
        if (res.reloginRequired) {
          this.auth.logout();
          this.router.navigate(['/login'], { queryParams: { emailChanged: 1 } });
          return;
        }

        this.success = 'Profilo aggiornato ✅';
        this.form.patchValue({ password: '', currentPassword: '' });
        // Nome e handle aggiornati anche nel menu utente (link al profilo pubblico).
        this.auth.updateIdentity(payload.username, payload.handle);
      },
      error: (err) => {
        this.saving = false;
        // Il backend spiega il motivo (password errata, email già usata, ...).
        this.error = err?.error?.message || 'Errore aggiornamento profilo.';
      },
    });
  }

  /** true se l'utente sta cambiando email o password (serve la password attuale). */
  changesCredentials(): boolean {
    const email = (this.form.value.email ?? '').trim().toLowerCase();
    const newPassword = (this.form.value.password ?? '').trim();
    return email !== this.originalEmail.toLowerCase() || newPassword.length > 0;
  }

  startDelete(): void {
    this.confirmingDelete = true;
    this.deletePassword = '';
    this.deleteError = null;
  }

  cancelDelete(): void {
    this.confirmingDelete = false;
    this.deletePassword = '';
    this.deleteError = null;
  }

  deleteAccount(): void {
    this.error = null;
    this.success = null;
    this.deleteError = null;

    if (!this.deletePassword) {
      this.deleteError = 'Inserisci la password attuale per confermare.';
      return;
    }

    this.deleting = true;

    this.profile.deleteMe(this.deletePassword).subscribe({
      next: () => {
        this.deleting = false;
        this.auth.logout();
        this.router.navigateByUrl('/register');
      },
      error: (err) => {
        this.deleting = false;
        this.deleteError = err?.error?.message || 'Errore eliminazione account.';
      },
    });
  }
}