import { Component, OnInit, inject, input, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { forkJoin } from 'rxjs';
import { AuthService } from '../../../core/auth/auth.service';
import { Roles } from '../../../core/auth/roles';
import { toAppError } from '../../../core/error/error.interceptor';
import { LoadState } from '../../../core/state/load-state';
import { Membership, MemberService } from '../../gym-settings/members/member.service';
import { StatusChipComponent } from '../../../shared/ui/status-chip.component';
import { ViewStateComponent } from '../../../shared/ui/view-state.component';
import { StaffAssignment, StaffAssignmentService } from './staff-assignment.service';

interface Row {
  assignment: StaffAssignment;
  name: string;
  open: boolean;
}

/** Trainer and nutritionist assignments on the client page. Only gym admins change them; history stays visible. */
@Component({
  selector: 'app-staff-assignments-panel',
  standalone: true,
  imports: [FormsModule, StatusChipComponent, ViewStateComponent],
  template: `
    <section class="card" aria-labelledby="staff-title">
      <h2 id="staff-title">Trainer and nutritionist</h2>
      <app-view-state [state]="state()" emptyMessage="No one is assigned yet." (retry)="load()">
        <ul>
          @for (row of rows(); track row.assignment.id) {
            <li data-testid="assignment">
              <span>
                <strong>{{ row.name }}</strong> · {{ row.assignment.assignment_role }}
                <span class="hint"
                  >from {{ row.assignment.starts_on }}
                  @if (row.assignment.ends_on) {
                    to {{ row.assignment.ends_on }}
                  }
                </span>
              </span>
              <app-status-chip
                [kind]="row.open ? 'on-track' : 'attention'"
                [label]="row.open ? 'Current' : 'Ended'"
              />
              @if (isAdmin && row.open) {
                <button type="button" data-testid="end" (click)="end(row)">
                  End assignment<span class="sr"> for {{ row.name }}</span>
                </button>
              }
            </li>
          }
        </ul>
      </app-view-state>

      @if (isAdmin) {
        <form (ngSubmit)="assign()" class="assign" aria-label="Assign staff">
          <label>
            Staff member
            <select
              name="staff"
              [ngModel]="selected()"
              (ngModelChange)="selected.set($event)"
              data-testid="staff-select"
            >
              <option value="">Choose…</option>
              @for (member of staff(); track member.id) {
                <option [value]="member.id">
                  {{ member.user?.full_name }} ({{ member.role }})
                </option>
              }
            </select>
          </label>
          <button type="submit" class="primary" [disabled]="!selected() || saving()">Assign</button>
        </form>
      }
      @if (problem()) {
        <p class="error" role="alert" data-testid="problem">{{ problem() }}</p>
      }
    </section>
  `,
  styles: `
    .card {
      display: flex;
      flex-direction: column;
      gap: 12px;
      max-width: 520px;
      margin-top: 16px;
      padding: 16px;
      background: var(--color-card);
      border-radius: var(--radius-card);
    }
    h2 {
      font: var(--text-headline);
      margin: 0;
    }
    ul {
      list-style: none;
      margin: 0;
      padding: 0;
      display: flex;
      flex-direction: column;
      gap: 8px;
    }
    li {
      display: flex;
      align-items: center;
      justify-content: space-between;
      gap: 8px;
      font: var(--text-subhead);
    }
    .hint {
      font: var(--text-footnote);
      color: var(--color-secondary);
    }
    .sr {
      position: absolute;
      width: 1px;
      height: 1px;
      overflow: hidden;
      clip: rect(0 0 0 0);
    }
    .assign {
      display: flex;
      align-items: flex-end;
      gap: 12px;
    }
    label {
      display: flex;
      flex-direction: column;
      gap: 4px;
      font: var(--text-subhead);
      font-weight: 600;
      flex: 1;
    }
    select {
      min-height: 44px;
      padding: 0 12px;
      border: 1px solid var(--color-separator);
      border-radius: var(--radius-row);
      font: var(--text-body);
      background: #fff;
    }
    .error {
      font: var(--text-footnote);
      color: #b3261e;
      margin: 0;
    }
    button {
      min-height: 44px;
      min-width: 44px;
      padding: 0 16px;
      border-radius: var(--radius-row);
      border: 1px solid var(--color-separator);
      background: #fff;
      font: var(--text-subhead);
      cursor: pointer;
    }
    button.primary {
      background: var(--color-accent);
      color: #fff;
      border: 0;
    }
    button:disabled {
      opacity: 0.5;
      cursor: default;
    }
    button:focus-visible,
    select:focus-visible {
      outline: 2px solid var(--color-accent);
      outline-offset: 2px;
    }
  `,
})
export class StaffAssignmentsPanelComponent implements OnInit {
  private readonly assignments = inject(StaffAssignmentService);
  private readonly members = inject(MemberService);
  private readonly auth = inject(AuthService);

  readonly clientId = input.required<string>();

  readonly isAdmin = this.auth.hasAnyRole([Roles.GymAdmin]);
  readonly state = signal<LoadState<Row[]>>({ status: 'loading' });
  readonly staff = signal<Membership[]>([]);
  readonly selected = signal('');
  readonly saving = signal(false);
  readonly problem = signal('');

  ngOnInit(): void {
    this.load();
  }

  rows(): Row[] {
    const state = this.state();
    return state.status === 'success' ? state.data : [];
  }

  load(): void {
    this.state.set({ status: 'loading' });
    const people = this.members.list();
    forkJoin([this.assignments.list(this.clientId()), people]).subscribe({
      next: ([assignments, members]) => {
        this.staff.set(members.filter((m) => m.role === 'trainer' || m.role === 'nutritionist'));
        const names = new Map(members.map((m) => [m.id, m.user?.full_name ?? 'Unknown']));
        const rows = assignments.map((assignment) => ({
          assignment,
          name: names.get(assignment.staff_membership_id) ?? 'Staff member',
          open: !assignment.ends_on || assignment.ends_on >= this.today(),
        }));
        this.state.set(rows.length === 0 ? { status: 'empty' } : { status: 'success', data: rows });
      },
      error: (error: unknown) => this.state.set({ status: 'error', error: toAppError(error) }),
    });
  }

  assign(): void {
    const member = this.staff().find((m) => m.id === this.selected());
    if (!member) return;
    this.saving.set(true);
    this.problem.set('');
    this.assignments
      .assign(this.clientId(), {
        staff_membership_id: member.id,
        assignment_role: member.role as 'trainer' | 'nutritionist',
      })
      .subscribe({
        next: () => {
          this.saving.set(false);
          this.selected.set('');
          this.load();
        },
        error: (error: unknown) => {
          this.saving.set(false);
          this.problem.set(toAppError(error).message);
        },
      });
  }

  end(row: Row): void {
    this.problem.set('');
    this.assignments.endOn(this.clientId(), row.assignment.id, this.today()).subscribe({
      next: () => this.load(),
      error: (error: unknown) => this.problem.set(toAppError(error).message),
    });
  }

  private today(): string {
    return new Date().toISOString().slice(0, 10);
  }
}
