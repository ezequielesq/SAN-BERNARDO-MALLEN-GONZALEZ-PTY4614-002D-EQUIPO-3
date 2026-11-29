-- V6 · Versión de sesión: el token lleva la versión vigente de su usuario. Cambiar la contraseña o desactivar la
-- cuenta la incrementa y deja sin efecto los tokens anteriores, aunque la cuenta se reactive antes de que expiren.
-- No es un dato de negocio: sin Envers.

ALTER TABLE usuarios ADD COLUMN version_sesion integer NOT NULL DEFAULT 0;
