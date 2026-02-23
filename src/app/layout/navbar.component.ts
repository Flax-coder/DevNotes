import { Component, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { Router, RouterLink, RouterLinkActive } from '@angular/router';
import { AuthService } from '../auth/auth.service';

@Component({
  selector: 'app-navbar',
  standalone: true,
  imports: [CommonModule, RouterLink, RouterLinkActive],
  templateUrl: './navbar.component.html',
  styleUrls: ['./navbar.component.css'],
})
export class NavbarComponent {
  auth = inject(AuthService);
  private router = inject(Router);

  logout() {
    this.auth.logout();
    this.router.navigateByUrl('/');
  }

  isWriterOrAdmin(): boolean {
    return this.auth.hasAnyRole('WRITER', 'ADMIN');
  }

  isRevisorOrAdmin(): boolean {
    return this.auth.hasAnyRole('REVISOR', 'ADMIN');
  }
}
