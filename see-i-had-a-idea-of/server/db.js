import pg from "pg";

const { Pool } = pg;

export const pool = new Pool({
  connectionString: process.env.DATABASE_URL,
  ssl: {
    rejectUnauthorized: false
  },
  max: 5
});

export async function verifyDatabase() {
  const result = await pool.query("select now() as server_time");
  console.log("Database connected:", result.rows[0].server_time);
}
