# BlueMoon Frontend

React frontend for the BlueMoon apartment fee management system.

## Getting started

```bash
npm install
npm start
```

The app runs at [http://localhost:3000](http://localhost:3000) and expects the
backend API at `REACT_APP_API_BASE_URL` (see `.env`; `src/services/apiConfig.js`
appends `/api` and falls back to `http://localhost:9090/api`).

## Scripts

- `npm start` – start the development server
- `npm run build` – create a production build
- `npm test` – run the test runner

## License

This project includes code derived from Horizon UI, which is distributed under
the MIT License. See [LICENSE](./LICENSE) for the original attribution.
