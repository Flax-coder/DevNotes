import { CommonModule } from '@angular/common';
import { Component, inject } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router } from '@angular/router';

import { CareerRequestsService } from '../../services/career-requests.service';

@Component({
  selector: 'app-career-request',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule],
  templateUrl: './career-request.component.html',
  styleUrl: './career-request.component.css',
})
export class CareerRequestComponent {
  private fb = inject(FormBuilder);
  private api = inject(CareerRequestsService);
  private router = inject(Router);

  saving = false;
  error: string | null = null;
  success: string | null = null;

  form = this.fb.nonNullable.group({
    body: ['', [Validators.required, Validators.minLength(10), Validators.maxLength(1000)]],
  });

  submit() {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }

    this.saving = true;
    this.error = null;
    this.success = null;

    const payload = { roleName: 'MODERATOR' as const, body: this.form.controls.body.value.trim() };

    this.api.create(payload).subscribe({
      next: () => {
        this.saving = false;
        this.success = 'Candidatura inviata! Un admin la valuterà a breve.';
        setTimeout(() => this.router.navigateByUrl('/'), 800);
      },
      error: (err) => {
        this.saving = false;
        // Es. "Hai già i permessi di moderazione"
        this.error = err?.error?.message || 'Errore durante l’invio della candidatura.';
      },
    });
  }
}