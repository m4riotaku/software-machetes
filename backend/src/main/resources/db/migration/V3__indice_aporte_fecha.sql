-- Los reportes de aportes filtran por rango de fechas en toda la jerarquía.
-- Sin este índice, cada consulta recorría la tabla completa (millones de filas).
CREATE INDEX ix_aporte_fecha ON aporte (fecha_aporte, iglesia_receptora_id);
