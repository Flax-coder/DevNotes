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

  form = this.fb.group({
    roleName: ['WRITER', [Validators.required]],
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

    const payload = this.form.getRawValue() as { roleName: 'WRITER' | 'REVISOR'; body: string };

    this.api.create(payload).subscribe({
      next: () => {
        this.saving = false;
        this.success = 'Richiesta inviata! Un admin la valuterà a breve.';
        // opzionale: redirect dopo 1s
        setTimeout(() => this.router.navigateByUrl('/'), 800);
      },
      error: () => {
        this.saving = false;
        this.error = 'Errore durante l’invio della richiesta.';
      },
    });
  }
}