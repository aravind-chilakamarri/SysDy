# Open the app on your phone (same Wi‑Fi)

Use these steps to use the mobile-first app on your phone while the backend and frontend run on your computer.

## 1. Find your computer’s IP address

- **Mac:** System Settings → Network → Wi‑Fi → Details, or run in Terminal:
  ```bash
  ipconfig getifaddr en0
  ```
- **Windows:** `ipconfig` in Command Prompt and look for “IPv4 Address” under your Wi‑Fi adapter.
- Example: `192.168.1.5`

Your phone and computer must be on the **same Wi‑Fi network**.

## 2. Start the backend

From the project root:

```bash
cd backend
./mvnw spring-boot:run
```

Leave it running. The API will be at `http://<YOUR_IP>:8080` (e.g. `http://192.168.1.5:8080`).

## 3. Point the frontend at your IP and start it

The app in the browser (including on your phone) needs to call your computer’s IP, not `localhost`.

**Option A – one-off (replace with your IP):**

```bash
cd frontend
NEXT_PUBLIC_API_URL=http://192.168.1.5:8080 npm run dev:mobile
```

**Option B – use a local env file:**

1. Copy the example:  
   `cp .env.mobile.example .env.local`
2. Edit `.env.local` and set:  
   `NEXT_PUBLIC_API_URL=http://192.168.1.5:8080`  
   (use your actual IP.)
3. Run:

   ```bash
   npm run dev:mobile
   ```

`dev:mobile` runs the dev server so it’s reachable on your network (not only localhost).

## 4. Open the app on your phone

On your phone’s browser, go to:

**http://\<YOUR_IP\>:3000**

Example: `http://192.168.1.5:3000`

Bookmark it for quick access. Log in or sign up as usual; the app will talk to the backend on your computer.

## Add to Home Screen (iPhone)

To install the app on your home screen so it opens like an app:

### Safari (recommended on iPhone)

1. Open **Safari** and go to `http://<YOUR_IP>:3000`.
2. Tap the **Share** button (square with an arrow pointing up).  
   - On iPhone it’s usually at the **bottom** of the screen; sometimes at the top.
3. In the share sheet, **scroll down** and look for **“Add to Home Screen”**.
4. If you **don’t see “Add to Home Screen”** (common on iOS 18+):
   - Scroll to the **bottom** of the Share menu.
   - Tap **“Edit Actions”** (or “More”).
   - Find **“Add to Home Screen”** and tap the **+** to add it to your actions, then tap **Done**.
5. Tap **“Add to Home Screen”**, edit the name if you want, then tap **Add**.

### Chrome on iPhone

1. Open Chrome and go to `http://<YOUR_IP>:3000`.
2. Tap the **three dots** (⋮) in the bottom bar (or top right).
3. Look for **“Add to Home Screen”** or **“Install”** in the menu, or tap **Share** and then **“Add to Home Screen”**.

### If it still doesn’t appear

- Turn off **Private Browsing** (Safari: open a new tab and check the bottom – switch to a normal tab).
- Use **Safari**; Chrome on iOS sometimes hides or moves the option.
- Make sure you’re on the app page (`http://<YOUR_IP>:3000`) when you open the Share menu.

## Troubleshooting

- **Can’t load / blank screen:**  
  - Phone and computer on same Wi‑Fi?  
  - `NEXT_PUBLIC_API_URL` in the frontend must use your computer’s IP and port 8080 (e.g. `http://192.168.1.5:8080`).  
  - Restart the frontend after changing `.env.local` so the new URL is picked up.

- **Login/API errors:**  
  Backend must be running and reachable. From the phone’s browser you can’t test `localhost`; use `http://<YOUR_IP>:8080` (e.g. in a new tab) to confirm the API is up.

- **Firewall:**  
  If the phone can’t connect, allow incoming connections on ports **3000** (frontend) and **8080** (backend) for your computer’s local network (e.g. “Private” or “Home” network).
