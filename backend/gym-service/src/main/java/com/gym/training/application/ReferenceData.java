package com.gym.training.application;

import com.gym.training.domain.ReferenceRepository;
import jakarta.enterprise.context.ApplicationScoped;
import java.util.List;

/** Muscles and equipment, for filters and exercise forms. */
@ApplicationScoped
public class ReferenceData {

  private final ReferenceRepository reference;

  public ReferenceData(ReferenceRepository reference) {
    this.reference = reference;
  }

  public List<ReferenceRepository.Muscle> muscles(int afterId, int limit) {
    return reference.muscles(afterId, limit);
  }

  public List<ReferenceRepository.Equipment> equipment(int afterId, int limit) {
    return reference.equipment(afterId, limit);
  }
}
