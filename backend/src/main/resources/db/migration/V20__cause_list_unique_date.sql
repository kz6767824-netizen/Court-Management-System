-- Decision D3: one cause list per hearing date. An unpublished list is regenerated in place.
ALTER TABLE cause_list ADD CONSTRAINT uk_cause_list_hearing_date UNIQUE (hearing_date);
