# EtaDrive 8.1

The V2V schema update has already been applied to Gintani. Skip the database installation steps in START_HERE.md for this project.

1. In Google Cloud create or use a Web OAuth client. Add this authorized redirect URI
   https://bdmwcdokbptuohkccefe.supabase.co/auth/v1/callback
2. In Supabase Authentication > Providers > Google enable Google and save the Web client ID and secret there only. Add test users in Google if in testing mode.
3. In Supabase Authentication > URL Configuration add both exact redirect URLs
   - in.techgium.drive.s3://auth/callback
   - in.techgium.drive.wroom://auth/callback
4. With the car stationary open Log & sync and choose Continue with Google. Check the chosen account before consenting. Pending unassigned readings upload to the first account. Check the sync count in both apps. Browser login interrupts the BLE control session. Reconnect manually.
5. Check both vehicle IDs in etadrive_samples. Test sign-out and retry. Email login remains available.

New test signatures. Sync old queues before any uninstall. APKs use separate BLE services. Use the paired firmware in this bundle. No physical test or live Google login performed.
