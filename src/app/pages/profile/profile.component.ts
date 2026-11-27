import { CommonModule } from '@angular/common';
import { Component, OnInit } from '@angular/core';
import { FormBuilder, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router } from '@angular/router';

import { ProfileService } from '../../services/profile.service';
import { AuthService } from '../../auth/auth.service';

type MeDto = {
  username: string;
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
  imports: [CommonModule, ReactiveFormsModule],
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

  form: FormGroup;

  constructor(
    private fb: FormBuilder,
    private profile: ProfileService,
    private auth: AuthService,
    private router: Router
  ) {
    this.form = this.fb.group({
      username: ['', [Validators.required, Validators.maxLength(100)]],
      email: ['', [Validators.required, Validators.email, Validators.maxLength(100)]],
      password: [''],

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
          email: me.email ?? '',
          password: '',

          bio: me.bio ?? '',
          avatarUrl: me.avatarUrl ?? '',
          roleTitle: me.roleTitle ?? '',
          githubUrl: me.githubUrl ?? '',
          linkedinUrl: me.linkedinUrl ?? '',
          portfolioUrl: me.portfolioUrl ?? '',
        });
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

    this.saving = true;

    const raw = this.form.getRawValue() as {
      username: string;
      email: string;
      password?: string;
      bio?: string;
      avatarUrl?: string;
      roleTitle?: string;
      githubUrl?: string;
      linkedinUrl?: string;
      portfolioUrl?: string;
    };

    const password = raw.password?.trim();

    const payload: any = {
      username: raw.username?.trim(),
      email: raw.email?.trim(),
      bio: raw.bio?.trim(),
      avatarUrl: raw.avatarUrl?.trim(),
      roleTitle: raw.roleTitle?.trim(),
      githubUrl: raw.githubUrl?.trim(),
      linkedinUrl: raw.linkedinUrl?.trim(),
      portfolioUrl: raw.portfolioUrl?.trim(),
      ...(password ? { password } : {}),
    };

    this.profile.update(payload).subscribe({
      next: () => {
        this.saving = false;
        this.success = 'Profilo aggiornato ✅';
        this.form.patchValue({ password: '' });
      },
      error: (err) => {
        this.saving = false;
        this.error =
          err?.status === 409
            ? 'Email già registrata.'
            : 'Errore aggiornamento profilo.';
      },
    });
  }

  deleteAccount(): void {
    this.error = null;
    this.success = null;

    const ok = confirm(
      'Sei sicuro? Questa azione elimina il tuo account e non è reversibile.'
    );
    if (!ok) return;

    this.deleting = true;

    this.profile.deleteMe().subscribe({
      next: () => {
        this.deleting = false;
        this.auth.logout();
        this.router.navigateByUrl('/register');
      },
      error: () => {
        this.deleting = false;
        this.error = 'Errore eliminazione account.';
      },
    });
  }
}