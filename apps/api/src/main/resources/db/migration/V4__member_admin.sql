-- A person has at most one active membership. Where an earlier version let someone hold several,
-- only the oldest stays active.
UPDATE ORG_MEMBERS m
SET IS_ACTIVE = FALSE, UPDATED_ON = now()
WHERE m.IS_ACTIVE AND NOT m.IS_DELETED
  AND EXISTS (SELECT 1 FROM ORG_MEMBERS o
              WHERE o.USER_ID = m.USER_ID AND o.IS_ACTIVE AND NOT o.IS_DELETED AND o.ID < m.ID);

CREATE UNIQUE INDEX UK_ORG_MEMBERS_ACTIVE_USER ON ORG_MEMBERS (USER_ID)
    WHERE IS_ACTIVE AND NOT IS_DELETED;

-- The activity list of an organization is read newest first, so this index serves it completely.
DROP INDEX IDX_ACTIVITY_LOG_ORG;
CREATE INDEX IDX_ACTIVITY_LOG_ORG_CREATED ON ACTIVITY_LOG (ORG_ID, CREATED_ON DESC, ID DESC);
