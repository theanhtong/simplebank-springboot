ALTER TABLE entries ADD COLUMN transfer_id bigint REFERENCES transfers (id);

-- Link existing entries. Account rows were locked during each transfer, so the nth
-- entry of an account with a given amount belongs to its nth transfer of that amount.
WITH numbered_entries AS (
    SELECT id, account_id, amount,
           row_number() OVER (PARTITION BY account_id, amount ORDER BY id) AS n
    FROM entries
    WHERE type = 'TRANSFER'
),
transfer_sides AS (
    SELECT id, from_account_id AS account_id, -amount AS amount FROM transfers
    UNION ALL
    SELECT id, to_account_id, amount FROM transfers
),
numbered_transfers AS (
    SELECT id, account_id, amount,
           row_number() OVER (PARTITION BY account_id, amount ORDER BY id) AS n
    FROM transfer_sides
)
UPDATE entries e
SET transfer_id = t.id
FROM numbered_entries ne
JOIN numbered_transfers t USING (account_id, amount, n)
WHERE e.id = ne.id;

ALTER TABLE entries ADD CONSTRAINT entries_transfer_id_check
    CHECK ((type = 'TRANSFER') = (transfer_id IS NOT NULL));
