-- Migration to extend OAuth2 token columns to support longer tokens
-- Google and other providers issue tokens that can exceed 255 characters

-- First, check if columns exist and extend their sizes if they do
-- Otherwise add them with the correct sizes
DO $$
BEGIN
  -- Check if provider_access_token exists, if so extend it
  IF EXISTS (SELECT 1 FROM information_schema.columns WHERE table_name = 'users' AND column_name = 'provider_access_token') THEN
    ALTER TABLE users ALTER COLUMN provider_access_token TYPE VARCHAR(2000);
  ELSE
    ALTER TABLE users ADD COLUMN provider_access_token VARCHAR(2000);
  END IF;
  
  -- Check if provider_refresh_token exists, if so extend it
  IF EXISTS (SELECT 1 FROM information_schema.columns WHERE table_name = 'users' AND column_name = 'provider_refresh_token') THEN
    ALTER TABLE users ALTER COLUMN provider_refresh_token TYPE VARCHAR(2000);
  ELSE
    ALTER TABLE users ADD COLUMN provider_refresh_token VARCHAR(2000);
  END IF;
  
  -- Check if provider_token_expiry exists, if not add it
  IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_name = 'users' AND column_name = 'provider_token_expiry') THEN
    ALTER TABLE users ADD COLUMN provider_token_expiry TIMESTAMP;
  END IF;
END $$;

-- Create index for OAuth2 provider lookups if not exists
CREATE INDEX IF NOT EXISTS idx_auth_provider_provider_id ON users(auth_provider, provider_id);
