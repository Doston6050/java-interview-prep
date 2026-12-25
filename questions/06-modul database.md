# Lesson 1

* Ma'lumotlar ombori(Database) nima ?
* DBMS nima ?
* DBMS ni qandey turlari bor ?
* RDBMS nima ?
* DBMS bilan RDBMS ni nima farqi bor ?
* SQL nima ?
* Query nima ?
* SQL ni qandey elementlari bor ?
* DDL nima ?
* DML nima ?
* TCL nima ?
* DQL nima ?
* Client Server model nima ?
* Postgresql uchun qandey client larni bilasiz ?

# Lesson 2

* Table nima ?
* upsert nima ?
* PSQL dagi qandey muhim command larni bilasiz ?
* Constraint nima ?
* PostgreSQL da qanday constraint lar bor ?
* foreign key constraint nima ?
* unique constraint nima ?
* check constraint nima ?
* not null constraint nima ?
* primary key constraint nima ?

# Lesson 3

* **PostgreSQL** da qandey raqamli tip lar bor ?
* **timestamp** va **timestamptz** nima farqi bor ?
* Qanday usullarda **uuid** yaratsa bo'ladi ?
* **hstore** qayday ma'lumot turi xisoblanadi ?
* **json** da **->** va **->>** farqlari nima ?
* qanday usullar da **custom** data tip yaratish mumkin ?
* **domain** bilan **type** ni nima fariq bor ?
* **sequence** nima ?
* **generated as identity** nima ?
* **temp** yoki **temporary** table qanday table ?
* **copy table** qanday table ?

# Lesson 4

* column alies nima ?
* **order by clause** ni tushuntiring ?
* **distinct** nima ?
* **between** operaatori nima uchun kerak ?
* **like** va **ilike** operatorlarini faqri qanday
* **all**, **any**, **exists** vazifalari, nima maqsadlar da ishlatiladi ?

# Lesson 5

* **CONCAT_WS**  funksiyasini vazifasi nima ?
* **to_date**  funksiyasini vazifasi nima va qandey ishlaydi ?
* **like** va **ilike** ni farqi nima ?
* **similar to** ning vazifasi nima ?
* **posix regular expression** ning vazifasi nima ?

# Lesson 6

* **GROUP BY Statement** qachon ishlatiladi(nima uchun kerak) ?
* **GROUP BY Statement** sintaksisi qanday ?
* **Having clause** qachon ishlatiladi ?
* **Having clause** sintaksisi qanday ?
* **Having clause** va **Where clause** qanday farqi bor ?
* **Union Statement** ning vazifasi nima, nima uchun ishlatiladi ?
* **Union Statement** sintaksisi qanday ?
* **Intersect Statement** nima ?
* **Intersect Statement** ni sintaksisi qanday ?
* **Except Statement** nima ?
* **Except Statement** ni sintaksisi qanday ?
* **View** nima ?
* **Virtual table** nima ?
* **Standart view** qanday ishlaydi ?
* **Materialized view** nima ?
* **Materialized view** qanday ishlaydi ?
* Qanday qilib **Materialized view** dagi ma'lumotlarni yangilash mumkin ?

# Lesson 7

* **PL/pgSQL** nima ?
* Nima uchun **PL/pgSQL** foydalanish kerak ?
* **Dollar-Quoted string constant** nima ?
* **Anonymous block** nima ?
* **rowtype** qanday o'zgaruvchi ?
* **record** qanday o'zgaruvchi ?
* Qanday qilib o'zgaruvchilarni **constant** qilib qo'ysa bo'ladi ?
* **IF statement** sintaksisi qanday ?
* **CASE statement** sintaksisi qanday ?
* **PL/pgSQL** da qanday usullarda **sikl** hosil qilsa boladi ?

# Lesson 8

* **RAISE statement** ning maqsadi sintaksisi ?
* **RAISE statement** da nechta **level** bor ?
* **RAISE statement** da **default level** qanday ?
* **Exception handling** qanday amalga oshiriladi **PL/pgSQL** da ?
* **function** nima ?
* **procedure** nima ?
* **in**, **out**, **inout** parameter lar farqilari ?
* **Function** dan qanday qilib table qaytarish mumin ?
* **Trigger** nima ?

# Lesson 9

* **ACID** nima ?
* **Transaction** nima ?
* **rollback** ning vazifasi nima ?
* **savepoint** ning vazifasi nima ?
* Table ni join qilish nima degani ?
* **Postgresql** da necha xil join bor ?
* **Natural join** qanday join ?
* **index** nima uhcun ishlatiladi ?
* **unique index** bilan **index** ni farqi nima ?

# Lesson 10

* **Postgresql** da **ROLE** qanday tushuncha ?
* **Role** yaratish sintaksisi qanday ?
* **grant** ning vazifasi nima ?
* **revoke** ning vazifasi qanday ?
* **Tablespace** nima ?
* Qanday qilib _custom_ **tablespace** yaratish mumkin ?
* **Schema** nima ?





# Lesson 11

* **Normalizatsiya** nima va nima uchun kerak ?
* **1NF**, **2NF** va **3NF** nima ?
* **BCNF** nima ?
* **Denormalizatsiya** nima va qachon ishlatiladi ?
* **PRIMARY KEY** va **UNIQUE** ning farqi nima ?
* **DELETE**, **TRUNCATE** va **DROP** ning farqi nima ?
* **CHAR**, **VARCHAR** va **TEXT** ning farqi nima ?
* **INNER**, **LEFT**, **RIGHT**, **FULL**, **CROSS** va **self join** ga misol keltiring ?
* **Subquery** va **JOIN** ning farqi nima, **correlated subquery** nima ?
* **CTE (WITH)** nima, **recursive CTE** nima uchun kerak ?
* **Window function** nima va uning **GROUP BY** dan farqi nima ?
* **ROW_NUMBER**, **RANK** va **DENSE_RANK** ning farqi nima ?
* **LAG** va **LEAD** nima uchun ishlatiladi ?
* Ikkinchi eng katta maoshni qanday topasiz ?
* Dublikat qatorlarni qanday topasiz va o'chirasiz ?
* Har bir guruhdan **top-N** qatorni qanday olasiz ?

# Lesson 12

* **MVCC** nima va **PostgreSQL** da qanday ishlaydi ?
* **VACUUM** nima uchun kerak ?
* **PostgreSQL** da qanday **lock** lar bor ?
* **SELECT ... FOR UPDATE** nima ?
* **Lost update** nima va uning oldi qanday olinadi ?
* **Optimistic** va **pessimistic locking** ning farqi nima ?
* Database da **deadlock** qanday yuz beradi va uning oldi qanday olinadi ?
* **EXPLAIN** va **EXPLAIN ANALYZE** nima, **Seq Scan**, **Index Scan** va **Bitmap Scan** qanday farq qiladi ?
* **Index** qachon ishlatilmaydi ?
* **Composite** va **covering index** nima ?
* **Clustered** va **non-clustered index** ning farqi nima ?
* **OFFSET** va **keyset pagination** ning farqi nima ?
* **Partitioning** nima ?
* **Replication** nima ?
* **Sharding** nima va u **partitioning** dan nimasi bilan farq qiladi ?
* **SQL** va **NoSQL** database larning farqi nima ?
* **CAP teoremasi** nima ?
