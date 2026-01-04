-- Migration to support OAuth2 authentication with Facebook
ALTER TABLE users 
ADD COLUMN auth_provider VARCHAR(50) DEFAULT 'LOCAL' NOT NULL,
ADD COLUMN provider_id VARCHAR(255),
ALTER COLUMN password DROP NOT NULL;

-- Create index for OAuth2 provider lookups
CREATE INDEX idx_auth_provider_provider_id ON users(auth_provider, provider_id);
