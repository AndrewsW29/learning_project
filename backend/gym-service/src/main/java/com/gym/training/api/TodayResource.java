package com.gym.training.api;

import com.gym.shared.application.CurrentUser;
import com.gym.shared.domain.Roles;
import com.gym.training.application.TodayPlanService;
import com.gym.training.domain.TodayPlan;
import jakarta.annotation.security.RolesAllowed;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import java.util.UUID;
import org.eclipse.microprofile.jwt.JsonWebToken;

/** Today's plan for a client. Field names follow TodayPlan in docs/swagger/openapi.yaml. */
@Path("/gyms/{gym_id}/clients/{client_id}/today")
@Produces("application/json")
@RolesAllowed({Roles.GYM_ADMIN, Roles.TRAINER, Roles.NUTRITIONIST, Roles.CLIENT})
public class TodayResource {

  private final TodayPlanService plans;
  private final CurrentUser currentUser;
  private final JsonWebToken jwt;

  public TodayResource(TodayPlanService plans, CurrentUser currentUser, JsonWebToken jwt) {
    this.plans = plans;
    this.currentUser = currentUser;
    this.jwt = jwt;
  }

  public record ProgramView(UUID id, String name) {}

  public record NextDayView(
      UUID programDayId,
      String label,
      int weekNo,
      int dayNo,
      int exerciseCount,
      int estimatedMinutes) {}

  public record WeekView(int done, int planned) {}

  public record TodayView(
      UUID clientId,
      boolean blockedByClearance,
      ProgramView program,
      NextDayView nextDay,
      WeekView workoutsThisWeek) {}

  @GET
  public TodayView get(@PathParam("gym_id") UUID gymId, @PathParam("client_id") UUID clientId) {
    TodayPlan plan = plans.of(gymId, clientId, currentUser.idFor(jwt.getSubject()));
    return new TodayView(
        plan.clientId(),
        plan.blockedByClearance(),
        plan.program() == null ? null : new ProgramView(plan.program().id(), plan.program().name()),
        plan.nextDay() == null
            ? null
            : new NextDayView(
                plan.nextDay().programDayId(),
                plan.nextDay().label(),
                plan.nextDay().weekNo(),
                plan.nextDay().dayNo(),
                plan.nextDay().exerciseCount(),
                plan.nextDay().estimatedMinutes()),
        new WeekView(plan.workoutsDone(), plan.workoutsPlanned()));
  }
}
