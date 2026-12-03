import { ChangeDetectionStrategy, Component, OnInit, inject, output, signal } from '@angular/core';
import { RouterLink } from '@angular/router';

import { AuthService } from '../../auth/auth.service';
import { TagUsage } from '../../models/tag';
import { UserSummary } from '../../models/user-summary';
import { TagsService } from '../../services/tags.service';
import { UsersService } from '../../services/users.service';
import { AvatarComponent } from '../avatar/avatar.component';
import { FollowButtonComponent } from '../follow-button/follow-button.component';

/**
 * Colonna destra di home e feed: presentazione per chi non è registrato,
 * tag popolari e (da loggati) persone da seguire. Ogni riquadro è un extra:
 * se la sua richiesta fallisce semplicemente non compare.
 */
@Component({
  selector: 'app-side-panel',
  standalone: true,
  imports: [RouterLink, AvatarComponent, FollowButtonComponent],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './side-panel.component.html',
  styleUrl: './side-panel.component.css',
})
export class SidePanelComponent implements OnInit {
  private tagsService = inject(TagsService);
  private usersService = inject(UsersService);
  readonly auth = inject(AuthService);

  /** Dopo un segui / smetti di seguire: il feed può volersi ricaricare. */
  readonly followChanged = output<void>();

  readonly tags = signal<TagUsage[]>([]);
  readonly people = signal<UserSummary[]>([]);

  ngOnInit(): void {
    this.tagsService.popular(8).subscribe({
      next: (t) => this.tags.set(t),
      error: () => this.tags.set([]),
    });

    if (this.auth.isLoggedIn()) {
      this.usersService.getSuggestions(4).subscribe({
        next: (p) => this.people.set(p),
        error: () => this.people.set([]),
      });
    }
  }
}
