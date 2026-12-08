-- Teams must not keep a lead who was removed from the organization.
UPDATE TEAMS t
SET LEAD_USER_ID = NULL, UPDATED_ON = now()
FROM PRODUCTS p
WHERE p.ID = t.PRODUCT_ID
  AND t.LEAD_USER_ID IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM ORG_MEMBERS m
                  WHERE m.ORG_ID = p.ORG_ID AND m.USER_ID = t.LEAD_USER_ID AND NOT m.IS_DELETED);
