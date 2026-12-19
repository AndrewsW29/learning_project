import { Component, OnInit, inject, signal } from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import { toAppError } from '../../core/error/error.interceptor';
import { createListLoader } from '../../core/state/load-state';
import { StatusChipComponent } from '../../shared/ui/status-chip.component';
import { ViewStateComponent } from '../../shared/ui/view-state.component';
import { Program, ProgramService } from './program.service';

/** Programs list: templates and client programs, with a way to start a new template. */
@Component({
  selector: 'app-programs-page',
  standalone: true,
  imports: [RouterLink, StatusChipComponent, ViewStateComponent],
  template: `
    <nav aria-label="Breadcrumb" class="crumb">Home / Programs</nav>
    <div class="head">
      <h1>Programs</h1>
      <button
        type="button"
        class="primary"
        data-testid="new"
        [disabled]="creating()"
        (click)="newTemplate()"
      >
        New template
      </button>
    </div>
    <app-view-state
      [state]="loader.state()"
      emptyMessage="No programs yet."
      emptyActionLabel="New template"
      (emptyAction)="newTemplate()"
      (retry)="loader.load()"
    >
      <table>
        <thead>
          <tr>
            <th scope="col">Program</th>
            <th scope="col">Type</th>
            <th scope="col">Status</th>
          </tr>
        </thead>
        <tbody>
          @for (program of programs(); track program.id) {
            <tr data-testid="program">
              <td>
                <a [routerLink]="['/programs', program.id]"
                  ><strong>{{ program.name }}</strong></a
                >
              </td>
              <td>{{ program.is_template ? 'Template' : 'Client program' }}</td>
              <td>
                <app-status-chip
                  [kind]="
                    program.status === 'active'
                      ? 'on-track'
                      : program.status === 'draft'
                        ? 'info'
                        : 'attention'
                  "
                  [label]="program.status"
                />
              </td>
            </tr>
          }
        </tbody>
      </table>
    </app-view-state>
    @if (problem()) {
      <p role="alert" class="error" data-testid="problem">{{ problem() }}</p>
    }
  `,
  styles: `
    .crumb {
      font: var(--text-footnote);
      color: var(--color-secondary);
    }
    .head {
      display: flex;
      justify-content: space-between;
      align-items: flex-end;
    }
    h1 {
      font: var(--text-large-title);
      color: var(--color-label);
      margin: 4px 0 8px;
    }
    table {
      width: 100%;
      border-collapse: collapse;
      background: var(--color-card);
      border-radius: var(--radius-card);
    }
    th {
      text-align: left;
      padding: 8px;
      font: var(--text-footnote);
      color: var(--color-secondary);
    }
    td {
      padding: 12px 8px;
      border-top: 1px solid var(--color-separator);
      font: var(--text-subhead);
    }
    td a {
      color: var(--color-accent);
      text-decoration: none;
    }
    .error {
      font: var(--text-footnote);
      color: #b3261e;
    }
    button.primary {
      min-height: 44px;
      padding: 0 18px;
      border: 0;
      border-radius: var(--radius-row);
      background: var(--color-accent);
      color: #fff;
      font: var(--text-headline);
      cursor: pointer;
    }
    button:focus-visible,
    a:focus-visible {
      outline: 2px solid var(--color-accent);
      outline-offset: 2px;
    }
  `,
})
export class ProgramsPageComponent implements OnInit {
  private readonly service = inject(ProgramService);
  private readonly router = inject(Router);

  readonly loader = createListLoader(() => this.service.list());
  readonly creating = signal(false);
  readonly problem = signal('');

  ngOnInit(): void {
    this.loader.load();
  }

  programs(): Program[] {
    const state = this.loader.state();
    return state.status === 'success' ? state.data : [];
  }

  newTemplate(): void {
    this.creating.set(true);
    this.problem.set('');
    this.service.create({ name: 'New template', is_template: true }).subscribe({
      next: (program) => {
        this.creating.set(false);
        void this.router.navigate(['/programs', program.id]);
      },
      error: (error: unknown) => {
        this.creating.set(false);
        this.problem.set(toAppError(error).message);
      },
    });
  }
}
