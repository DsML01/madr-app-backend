-- liquibase formatted sql

-- changeset davi:20261207111000-1
ALTER TABLE "livro" DROP CONSTRAINT "fk_livro_romancista";
ALTER TABLE "livro"
    ADD CONSTRAINT "fk_livro_romancista" FOREIGN KEY ("livr_cd_romancista")
    REFERENCES "romancista" ("roma_cd_id") ON DELETE CASCADE;
