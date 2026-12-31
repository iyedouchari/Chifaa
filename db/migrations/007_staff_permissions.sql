GRANT INSERT (staff_id, login, password_hash, role, active, mfa_enabled),
      UPDATE (login, password_hash, role, active) ON staff TO chifaa_app;
