-- Programs can return to draft and participate in subsequent switches.
ALTER TABLE program_replacements
    DROP CONSTRAINT program_replacements_old_program_id_key,
    DROP CONSTRAINT program_replacements_new_program_id_key;
CREATE INDEX ix_program_replacements_old ON program_replacements(old_program_id);
CREATE INDEX ix_program_replacements_new ON program_replacements(new_program_id);
