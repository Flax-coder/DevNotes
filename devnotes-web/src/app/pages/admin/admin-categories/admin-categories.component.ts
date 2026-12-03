import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { AdminCategoriesService, CategoryDto } from '../../../services/admin-categories.service';
import { FormsModule } from '@angular/forms';

import { IconComponent } from '../../../shared/icon/icon.component';

@Component({
  selector: 'app-admin-categories',
  standalone: true,
  imports: [CommonModule, FormsModule, IconComponent],
  templateUrl: './admin-categories.component.html',
})
export class AdminCategoriesComponent implements OnInit {
  categories: CategoryDto[] = [];
  loading = false;
  error: string | null = null;

  newCategoryName = '';
  saving = false;

  constructor(private adminCategories: AdminCategoriesService) {}

  ngOnInit(): void {
    this.load();
  }

  load(): void {
    this.loading = true;
    this.error = null;

    this.adminCategories.getCategories().subscribe({
      next: (data) => { this.categories = data; this.loading = false; },
      error: () => { this.error = 'Errore nel caricamento categorie.'; this.loading = false; }
    });
  }

  deleteCategory(id: number, name: string): void {
    const sure = confirm(`Eliminare la categoria "${name}"?`);
    if (!sure) return;

    this.adminCategories.deleteCategory(id).subscribe({
      next: () => this.categories = this.categories.filter(c => c.id !== id),
      error: (err) => (this.error = err?.error?.message || 'Errore nell’eliminazione della categoria.'),
    });
  }

  submitCreateCategory(): void {
    const name = this.newCategoryName.trim();
    if (!name) return;

    this.saving = true;
    this.error = null;

    this.adminCategories.createCategory(name).subscribe({
      next: (created) => {
        this.categories = [created, ...this.categories];
        this.saving = false;
        this.newCategoryName = '';
      },
      error: (err) => {
        this.saving = false;
        this.error = err?.error?.message || 'Errore nella creazione della categoria.';
      },
    });
  }
}