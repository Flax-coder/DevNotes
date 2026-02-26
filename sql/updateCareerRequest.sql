UPDATE career_request
SET role_id = (SELECT id FROM roles WHERE name='ROLE_WRITER')
WHERE id = 6;