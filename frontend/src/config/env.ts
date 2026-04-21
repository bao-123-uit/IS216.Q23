const env = {
  API_URL: process.env.NEXT_PUBLIC_API_URL || "http://localhost:8080/api",
  APP_NAME: process.env.NEXT_PUBLIC_APP_NAME || "GoatWeddings",
  APP_VERSION: process.env.NEXT_PUBLIC_APP_VERSION || "1.0.0",
  IS_PRODUCTION: process.env.NODE_ENV === "production",
  IS_DEVELOPMENT: process.env.NODE_ENV === "development",
} as const;

export default env;
