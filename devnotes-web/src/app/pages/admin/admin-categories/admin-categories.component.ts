import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { AdminCategoriesService, CategoryDto } from '../../../services/admin-categories.service';
import { FormsModule } from '@angular/forms';

@Component({
  selector: 'app-admin-categories',
  standalone: true,
  imports: [CommonModule, FormsModule],
  templateUrl: './admin-categories.component.html',
  styleUrl: './admin-categories.component.css',
})
export class AdminCategoriesComponent implements OnInit {
  categories: CategoryDto[] = [];
  loading = false;
  error: string | null = null;

  showCreateModal = false;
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
      error: () => this.error = 'Errore nell’eliminazione categoria.',
    });
  }

  openCreateCategory(): void {
      this.error = null;
      this.newCategoryName = '';
      this.showCreateModal = true;
    }

  closeCreateCategory(): void {
    if (this.saving) return;
    this.showCreateModal = false;
  }

  onModalKeydown(event: KeyboardEvent): void {
    if (event.key === 'Escape') this.closeCreateCategory();
  }

  submitCreateCategory(): void {
    const name = this.newCategoryName.trim();
    if (!name) return;

    this.saving = true;
    this.error = null;

    this.adminCategories.createCategory(name).subscribe({
      next: (created) => {
        // aggiungo in cima
        this.categories = [created, ...this.categories];
        this.saving = false;
        this.showCreateModal = false;
        this.newCategoryName = '';
      },
      error: () => {
        this.saving = false;
        this.error = 'Errore nella creazione categoria.';
      },
    });
  }
}