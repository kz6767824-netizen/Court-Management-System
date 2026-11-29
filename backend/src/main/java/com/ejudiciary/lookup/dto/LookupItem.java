package com.ejudiciary.lookup.dto;

/** One dropdown entry: id + display name + the role's public number (judge no., bar no., litigant no.). */
public record LookupItem(Long id, String name, String number) {
}
