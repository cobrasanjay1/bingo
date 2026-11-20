-- A number can be called once per match and a sequence slot used once: the database itself now rejects
-- duplicate or concurrent calls even if application-level checks are bypassed.
CREATE UNIQUE INDEX uq_calls_room_number ON calls (room_id, number);
CREATE UNIQUE INDEX uq_calls_room_sequence ON calls (room_id, sequence);
