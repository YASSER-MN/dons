package fr.uca.dons.support;

import java.util.List;

public final class ContractHeader {

  /** The header comment of docs/design/resources.yaml gives these statuses to every resource. */
  public static final List<Integer> STATUSES = List.of(400, 401, 403, 405, 413, 500, 501);

  private ContractHeader() {}
}
