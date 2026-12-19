package com.gym.client.api;

import com.gym.client.application.ClientService;
import com.gym.client.domain.Client;
import com.gym.client.domain.ClientRepository;
import com.gym.shared.api.Paging;
import com.gym.shared.application.CurrentUser;
import com.gym.shared.domain.Change;
import com.gym.shared.domain.DomainException;
import com.gym.shared.domain.Roles;
import com.gym.shared.infrastructure.CursorPage;
import jakarta.annotation.security.RolesAllowed;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.PATCH;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.Response;
import java.net.URI;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.eclipse.microprofile.jwt.JsonWebToken;

/** Clients of a gym. Field names follow the Client schemas in docs/swagger/openapi.yaml. */
@Path("/gyms/{gym_id}/clients")
@Produces("application/json")
public class ClientResource {

  private static final Set<String> STAFF_FIELDS =
      Set.of(
          "date_of_birth",
          "sex_for_formulas",
          "gender_identity",
          "height_cm",
          "training_experience",
          "days_per_week",
          "equipment_access",
          "activity_level",
          "emergency_contact_name",
          "emergency_contact_phone",
          "notes");
  private static final Set<String> SELF_FIELDS =
      Set.of(
          "days_per_week", "equipment_access", "emergency_contact_name", "emergency_contact_phone");

  private final ClientService clients;
  private final CurrentUser currentUser;
  private final JsonWebToken jwt;

  public ClientResource(ClientService clients, CurrentUser currentUser, JsonWebToken jwt) {
    this.clients = clients;
    this.currentUser = currentUser;
    this.jwt = jwt;
  }

  public record ClientCreate(
      @NotBlank @Email String email,
      @NotBlank String fullName,
      String preferredName,
      String phone,
      @NotNull LocalDate dateOfBirth,
      @NotBlank String sexForFormulas,
      String genderIdentity,
      @NotNull Double heightCm,
      String trainingExperience,
      Integer daysPerWeek,
      String equipmentAccess,
      String activityLevel,
      String emergencyContactName,
      String emergencyContactPhone,
      String notes) {}

  public record UserSummary(
      UUID id, String email, String fullName, String preferredName, String phone) {}

  public record StaffView(UUID staffMembershipId, String assignmentRole, String fullName) {}

  public record ClientView(
      UUID id,
      UUID gymId,
      UUID membershipId,
      LocalDate dateOfBirth,
      String sexForFormulas,
      String genderIdentity,
      double heightCm,
      String trainingExperience,
      Integer daysPerWeek,
      String equipmentAccess,
      String activityLevel,
      String emergencyContactName,
      String emergencyContactPhone,
      String notes,
      Instant createdAt,
      Instant updatedAt,
      Instant deletedAt,
      UserSummary user,
      String membershipStatus,
      List<StaffView> assignedStaff) {

    static ClientView of(Client c) {
      return new ClientView(
          c.id(),
          c.gymId(),
          c.membershipId(),
          c.dateOfBirth(),
          c.sexForFormulas(),
          c.genderIdentity(),
          c.heightCm(),
          c.trainingExperience(),
          c.daysPerWeek(),
          c.equipmentAccess(),
          c.activityLevel(),
          c.emergencyContactName(),
          c.emergencyContactPhone(),
          c.notes(),
          c.createdAt(),
          c.updatedAt(),
          null,
          new UserSummary(
              c.userId(),
              c.person().email(),
              c.person().fullName(),
              c.person().preferredName(),
              c.person().phone()),
          c.membershipStatus(),
          c.assignedStaff().stream()
              .map(s -> new StaffView(s.staffMembershipId(), s.assignmentRole(), s.fullName()))
              .toList());
    }
  }

  @GET
  @RolesAllowed({Roles.GYM_ADMIN, Roles.TRAINER, Roles.NUTRITIONIST})
  public CursorPage<ClientView> list(
      @PathParam("gym_id") UUID gymId,
      @QueryParam("q") String q,
      @QueryParam("staff_membership_id") UUID staffMembershipId,
      @QueryParam("status") String status,
      @QueryParam("limit") Integer limit,
      @QueryParam("cursor") String cursor) {
    int pageSize = Paging.limit(limit);
    CursorPage.Cursor decoded = Paging.cursor(cursor);
    ClientRepository.Cursor after =
        decoded == null ? null : new ClientRepository.Cursor(decoded.createdAt(), decoded.id());
    var filter =
        new ClientRepository.Filter(
            q == null || q.isBlank() ? null : q.strip(), status, staffMembershipId);
    var rows = clients.list(gymId, caller(), filter, after, pageSize + 1);
    CursorPage<Client> page =
        CursorPage.of(rows, pageSize, c -> new CursorPage.Cursor(c.createdAt(), c.id()));
    return new CursorPage<>(page.data().stream().map(ClientView::of).toList(), page.pagination());
  }

  @POST
  @RolesAllowed({Roles.GYM_ADMIN, Roles.TRAINER})
  public Response create(@PathParam("gym_id") UUID gymId, @Valid ClientCreate in) {
    Client created =
        clients.create(
            gymId,
            caller(),
            new Client.NewClient(
                new Client.Person(in.email(), in.fullName(), in.preferredName(), in.phone()),
                in.dateOfBirth(),
                in.sexForFormulas(),
                in.genderIdentity(),
                in.heightCm(),
                in.trainingExperience(),
                in.daysPerWeek(),
                in.equipmentAccess(),
                in.activityLevel(),
                in.emergencyContactName(),
                in.emergencyContactPhone(),
                in.notes()));
    return Response.created(URI.create("/v1/gyms/" + gymId + "/clients/" + created.id()))
        .entity(ClientView.of(created))
        .build();
  }

  @GET
  @Path("/{client_id}")
  @RolesAllowed({Roles.GYM_ADMIN, Roles.TRAINER, Roles.NUTRITIONIST, Roles.CLIENT})
  public ClientView get(@PathParam("gym_id") UUID gymId, @PathParam("client_id") UUID clientId) {
    return ClientView.of(clients.get(gymId, clientId, caller()));
  }

  @PATCH
  @Path("/{client_id}")
  @RolesAllowed({Roles.GYM_ADMIN, Roles.TRAINER, Roles.CLIENT})
  public ClientView update(
      @PathParam("gym_id") UUID gymId,
      @PathParam("client_id") UUID clientId,
      Map<String, Object> body) {
    if (body == null || body.isEmpty()) {
      throw DomainException.badRequest("Send at least one field to change.");
    }
    boolean self = clients.isSelf(clientId, caller());
    for (String key : body.keySet()) {
      if (!STAFF_FIELDS.contains(key)) {
        throw DomainException.badRequest("Unknown property: " + key);
      }
      if (self && !SELF_FIELDS.contains(key)) {
        throw DomainException.forbidden(
            "You can change only your contact details and training preferences.");
      }
    }
    Client.StaffChange change =
        new Client.StaffChange(
            date(body, "date_of_birth"),
            text(body, "sex_for_formulas"),
            text(body, "gender_identity"),
            number(body, "height_cm"),
            text(body, "training_experience"),
            whole(body, "days_per_week"),
            text(body, "equipment_access"),
            text(body, "activity_level"),
            text(body, "emergency_contact_name"),
            text(body, "emergency_contact_phone"),
            text(body, "notes"));
    return ClientView.of(
        self
            ? clients.updateAsSelf(gymId, clientId, caller(), selfOf(change))
            : clients.updateAsStaff(gymId, clientId, caller(), change));
  }

  @DELETE
  @Path("/{client_id}")
  @RolesAllowed(Roles.GYM_ADMIN)
  public Response delete(@PathParam("gym_id") UUID gymId, @PathParam("client_id") UUID clientId) {
    clients.remove(gymId, clientId, caller());
    return Response.noContent().build();
  }

  private UUID caller() {
    return currentUser.idFor(jwt.getSubject());
  }

  private static Client.SelfChange selfOf(Client.StaffChange c) {
    return new Client.SelfChange(
        c.daysPerWeek(), c.equipmentAccess(), c.emergencyContactName(), c.emergencyContactPhone());
  }

  private static Change<String> text(Map<String, Object> body, String key) {
    if (!body.containsKey(key)) {
      return Change.keep();
    }
    Object value = body.get(key);
    if (value != null && !(value instanceof String)) {
      throw DomainException.invalidField(key, "Must be text.");
    }
    return Change.set((String) value);
  }

  private static Change<Double> number(Map<String, Object> body, String key) {
    if (!body.containsKey(key)) {
      return Change.keep();
    }
    Object value = body.get(key);
    if (!(value instanceof Number n)) {
      throw DomainException.invalidField(key, "Must be a number.");
    }
    return Change.set(n.doubleValue());
  }

  private static Change<Integer> whole(Map<String, Object> body, String key) {
    if (!body.containsKey(key)) {
      return Change.keep();
    }
    Object value = body.get(key);
    if (value == null) {
      return Change.set(null);
    }
    if (!(value instanceof Number n) || n.doubleValue() != n.intValue()) {
      throw DomainException.invalidField(key, "Must be a whole number.");
    }
    return Change.set(n.intValue());
  }

  private static Change<LocalDate> date(Map<String, Object> body, String key) {
    if (!body.containsKey(key)) {
      return Change.keep();
    }
    try {
      return Change.set(LocalDate.parse(String.valueOf(body.get(key))));
    } catch (DateTimeParseException e) {
      throw DomainException.invalidField(key, "Use a date like 1994-03-18.");
    }
  }
}
