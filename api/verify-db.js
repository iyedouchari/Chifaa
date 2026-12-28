require('dotenv').config();
const {Client}=require('pg');
const db=new Client({connectionString:process.env.DATABASE_URL});
async function verify(){
  await db.connect();
  try{
    const result=await db.query(`SELECT current_database() AS database,current_user AS role,
      current_setting('server_version') AS version,inet_server_port() AS port,
      (SELECT count(*) FROM pg_tables WHERE schemaname='public') tables,
      count(*) FILTER(WHERE contype='p') primary_keys,count(*) FILTER(WHERE contype='f') foreign_keys,
      count(*) FILTER(WHERE contype='c') checks,count(*) FILTER(WHERE NOT convalidated) unvalidated,
      (SELECT count(*) FROM users) patients,(SELECT count(*) FROM staff) staff
      FROM pg_constraint WHERE connamespace='public'::regnamespace`);
    console.table(result.rows);
    const r=result.rows[0];
    if(r.tables!=23||r.primary_keys!=23||r.foreign_keys!=28||r.unvalidated!=0) throw Error('Schema incomplete');
  }finally{await db.end();}
}
verify();
