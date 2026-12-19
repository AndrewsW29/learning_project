package com.gym.training.api;

import com.gym.shared.api.Paging;
import com.gym.shared.domain.DomainException;
import com.gym.shared.domain.Roles;
import com.gym.shared.infrastructure.CursorPage;
import com.gym.training.application.ReferenceData;
import jakarta.annotation.security.RolesAllowed;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.function.IntFunction;

/** Muscles and equipment (GET /muscles, GET /equipment): reference data shared by every gym. */
@Path("/")
@Produces("application/json")
@RolesAllowed({
  Roles.PLATFORM_ADMIN,
  Roles.GYM_ADMIN,
  Roles.TRAINER,
  Roles.NUTRITIONIST,
  Roles.CLIENT
})
public class ReferenceResource {

  private final ReferenceData reference;

  public ReferenceResource(ReferenceData reference) {
    this.reference = reference;
  }

  public record MuscleView(int id, String code, String name, String muscleGroup) {}

  public record EquipmentView(int id, String code, String name) {}

  @GET
  @Path("muscles")
  public CursorPage<MuscleView> muscles(
      @QueryParam("limit") Integer limit, @QueryParam("cursor") String cursor) {
    return page(
        limit,
        cursor,
        (after) ->
            reference.muscles(after, Paging.limit(limit) + 1).stream()
                .map(m -> new MuscleView(m.id(), m.code(), m.name(), m.muscleGroup()))
                .toList(),
        MuscleView::id);
  }

  @GET
  @Path("equipment")
  public CursorPage<EquipmentView> equipment(
      @QueryParam("limit") Integer limit, @QueryParam("cursor") String cursor) {
    return page(
        limit,
        cursor,
        (after) ->
            reference.equipment(after, Paging.limit(limit) + 1).stream()
                .map(e -> new EquipmentView(e.id(), e.code(), e.name()))
                .toList(),
        EquipmentView::id);
  }

  private static <T> CursorPage<T> page(
      Integer limit,
      String cursor,
      IntFunction<List<T>> fetch,
      java.util.function.ToIntFunction<T> idOf) {
    int pageSize = Paging.limit(limit);
    List<T> rows = fetch.apply(decode(cursor));
    boolean hasMore = rows.size() > pageSize;
    List<T> data = hasMore ? rows.subList(0, pageSize) : rows;
    String next = hasMore ? encode(idOf.applyAsInt(data.get(data.size() - 1))) : null;
    return new CursorPage<>(data, new CursorPage.Pagination(next, hasMore));
  }

  private static String encode(int id) {
    return Base64.getUrlEncoder()
        .withoutPadding()
        .encodeToString(String.valueOf(id).getBytes(StandardCharsets.UTF_8));
  }

  private static int decode(String cursor) {
    if (cursor == null) {
      return 0;
    }
    try {
      return Integer.parseInt(
          new String(Base64.getUrlDecoder().decode(cursor), StandardCharsets.UTF_8));
    } catch (RuntimeException e) {
      throw DomainException.badRequest("The cursor is not valid.");
    }
  }
}
