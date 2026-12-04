import { CommonModule } from '@angular/common';
import { Component, NgZone, OnInit, inject, signal } from '@angular/core';
import { FormBuilder, FormGroup, FormsModule, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';

import { ProfileService } from '../../services/profile.service';
import { HANDLE_PATTERN, HANDLE_RULES } from '../../utils/handle';
import { AuthService } from '../../auth/auth.service';
import { AvatarComponent } from '../../shared/avatar/avatar.component';
import { AvatarCropperComponent } from '../../shared/avatar-cropper/avatar-cropper.component';
import { EmojiPickerComponent } from '../../shared/emoji-picker/emoji-picker.component';
import { AVATAR_MAX_INPUT_BYTES, AVATAR_TYPES } from '../../utils/image';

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
};

@Component({
  selector: 'app-profile',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule, FormsModule, RouterLink, AvatarComponent, AvatarCropperComponent, EmojiPickerComponent],
  templateUrl: './profile.component.html',
  styleUrl: './profile.component.css'
})
export class ProfileComponent implements OnInit {
  loading = false;
  saving = false;
  deleting = false;

  error: string | null = null;
  success: string | null = null;

  /** Email con cui è stato caricato il profilo: serve per capire se l'utente la sta cambiando. */
  private originalEmail = '';
  signingOut = false;

  readonly handleRules = HANDLE_RULES;

  /** Conferma eliminazione account (al posto del confirm() del browser). */
  confirmingDelete = false;
  deletePassword = '';
  deleteError: string | null = null;

  /**
   * Foto profilo: si cambia con i pulsanti, non con il form.
   * Signal perché vengono aggiornati anche dopo un await, che sfugge al rilevamento
   * automatico dei cambiamenti di zone.js.
   */
  readonly avatarUrl = signal<string | null>(null);
  readonly avatarBusy = signal(false);
  readonly avatarError = signal<string | null>(null);
  /** File scelto e in attesa di essere inquadrato nella finestra di ritaglio. */
  readonly pendingAvatar = signal<File | null>(null);
  readonly avatarAccept = AVATAR_TYPES.join(',');

  private zone = inject(NgZone);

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
      password: ['', [Validators.minLength(8), Validators.maxLength(72)]],
      currentPassword: [''],

      bio: ['', [Validators.maxLength(500)]],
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
          roleTitle: me.roleTitle ?? '',
          githubUrl: me.githubUrl ?? '',
          linkedinUrl: me.linkedinUrl ?? '',
          portfolioUrl: me.portfolioUrl ?? '',
        });
        this.avatarUrl.set(me.avatarUrl || null);
        // Allinea anche l'header (es. sessione iniziata prima di caricare la foto).
        this.auth.updateAvatar(me.avatarUrl);
        this.originalEmail = me.email ?? '';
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

        this.success = 'Modifiche salvate.';
        if (res.token) {
          this.auth.replaceToken(res.token);
          this.success = 'Modifiche salvate. Password cambiata: gli altri dispositivi dovranno accedere di nuovo.';
        }
        // Nuova email: vale solo dopo il link inviato a quell'indirizzo, fino ad allora resta la vecchia.
        if (res.emailChangePending) {
          this.success = `Modifiche salvate. Ti abbiamo mandato un link a ${payload.email}: `
            + `l'email cambierà quando lo apri (vale 24 ore). Fino ad allora resta ${this.originalEmail}.`;
          this.form.patchValue({ email: this.originalEmail });
        }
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

  /** File scelto: si apre la finestra per inquadrarlo. */
  onAvatarSelected(event: Event): void {
    const input = event.target as HTMLInputElement;
    const file = input.files?.[0];
    input.value = ''; // così si può riscegliere lo stesso file
    if (!file) return;

    this.avatarError.set(null);
    if (!AVATAR_TYPES.includes(file.type)) {
      this.avatarError.set('Formato non supportato: usa JPEG, PNG o WebP.');
      return;
    }
    if (file.size > AVATAR_MAX_INPUT_BYTES) {
      this.avatarError.set('Il file è troppo grande (massimo 15 MB).');
      return;
    }

    this.pendingAvatar.set(file);
  }

  /** Foto inquadrata (256×256): si carica. */
  onAvatarCropped(image: Blob): void {
    this.pendingAvatar.set(null);
    this.avatarBusy.set(true);
    // Il ritaglio arriva dopo un await, fuori da zone.js: si rientra, così anche l'header si aggiorna subito.
    this.zone.run(() => this.uploadAvatar(image));
  }

  private uploadAvatar(image: Blob): void {
    this.profile.uploadAvatar(image).subscribe({
      next: (res) => {
        this.avatarBusy.set(false);
        this.avatarUrl.set(res.avatarUrl);
        this.auth.updateAvatar(res.avatarUrl);
      },
      error: (err) => {
        this.avatarBusy.set(false);
        this.avatarError.set(err?.error?.message || 'Caricamento non riuscito.');
      },
    });
  }

  removeAvatar(): void {
    this.avatarError.set(null);
    this.avatarBusy.set(true);
    this.profile.deleteAvatar().subscribe({
      next: () => {
        this.avatarBusy.set(false);
        this.avatarUrl.set(null);
        this.auth.updateAvatar(null);
      },
      error: (err) => {
        this.avatarBusy.set(false);
        this.avatarError.set(err?.error?.message || 'Rimozione non riuscita.');
      },
    });
  }

  /** "Esci da tutti i dispositivi": chiude ogni sessione aperta, anche questa. */
  signOutEverywhere(): void {
    if (this.signingOut) return;
    this.signingOut = true;
    this.auth.signOutEverywhere().subscribe({
      next: () => this.router.navigate(['/login'], { queryParams: { signedOutEverywhere: 1 } }),
      error: (err) => {
        this.signingOut = false;
        this.error = err?.error?.message || 'Non è stato possibile chiudere le sessioni, riprova.';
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