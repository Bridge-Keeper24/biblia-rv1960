use jni::JNIEnv;
use jni::objects::{JClass, JString};
use jni::sys::{jstring, jint};
use rusqlite::Connection;
use serde::Serialize;
use std::sync::Mutex;
use std::time::{SystemTime, UNIX_EPOCH};

#[derive(Serialize, Debug)]
struct Versiculo {
    libro: String,
    capitulo: i32,
    versiculo: i32,
    texto: String,
    book_number: i32,
}

lazy_static::lazy_static! {
    static ref DB: Mutex<Option<Connection>> = Mutex::new(None);
}

#[no_mangle]
pub extern "system" fn Java_com_Bridge_Keeper24_biblia_data_BibliaDatabase_initDb(
    mut env: JNIEnv,
    _class: JClass,
    db_path: JString,
) {
    let path: String = env.get_string(&db_path).expect("Error path").into();
    let conn = Connection::open(&path).expect("Error abriendo DB");
    
    conn.execute_batch(
        "CREATE TABLE IF NOT EXISTS favoritos (id INTEGER PRIMARY KEY AUTOINCREMENT, book_number INTEGER, capitulo INTEGER, versiculo INTEGER, es_capitulo INTEGER, fecha TEXT DEFAULT CURRENT_TIMESTAMP);
         CREATE TABLE IF NOT EXISTS bookmarks (id INTEGER PRIMARY KEY AUTOINCREMENT, book_number INTEGER, capitulo INTEGER, versiculo INTEGER, nota TEXT, fecha TEXT DEFAULT CURRENT_TIMESTAMP);
         CREATE TABLE IF NOT EXISTS ultimo_leido (id INTEGER PRIMARY KEY CHECK (id = 1), book_number INTEGER, capitulo INTEGER, fecha TEXT DEFAULT CURRENT_TIMESTAMP);
         CREATE INDEX IF NOT EXISTS idx_versiculos_book_chap ON versiculos(book_number, capitulo);
         CREATE INDEX IF NOT EXISTS idx_versiculos_texto ON versiculos(texto);"
    ).expect("Error creando tablas");
    
    *DB.lock().unwrap() = Some(conn);
}

#[no_mangle]
pub extern "system" fn Java_com_Bridge_Keeper24_biblia_data_BibliaDatabase_getCapitulo(
    mut env: JNIEnv, _class: JClass, book_number: jint, capitulo: jint,
) -> jstring {
    let db = DB.lock().unwrap();
    let conn = db.as_ref().unwrap();
    let mut stmt = conn.prepare(
        "SELECT l.long_name, v.versiculo, v.texto, v.book_number FROM versiculos v JOIN libros l ON v.book_number = l.book_number WHERE v.book_number = ? AND v.capitulo = ? ORDER BY v.versiculo"
    ).unwrap();
    
    let versiculos: Vec<Versiculo> = stmt.query_map([&book_number, &capitulo], |row| {
        Ok(Versiculo { libro: row.get(0)?, capitulo, versiculo: row.get(1)?, texto: row.get(2)?, book_number: row.get(3)? })
    }).unwrap().filter_map(|v| v.ok()).collect();
    
    env.new_string(serde_json::to_string(&versiculos).unwrap()).unwrap().into_raw()
}

#[no_mangle]
pub extern "system" fn Java_com_Bridge_Keeper24_biblia_data_BibliaDatabase_buscarTexto(
    mut env: JNIEnv, _class: JClass, texto_busqueda: JString,
) -> jstring {
    let texto: String = env.get_string(&texto_busqueda).unwrap().into();
    let patron = format!("%{}%", texto);
    let db = DB.lock().unwrap();
    let conn = db.as_ref().unwrap();
    
    let mut stmt = conn.prepare(
        "SELECT l.long_name, v.capitulo, v.versiculo, v.texto, v.book_number FROM versiculos v JOIN libros l ON v.book_number = l.book_number WHERE v.texto LIKE ? LIMIT 100"
    ).unwrap();
    
    let resultados: Vec<Versiculo> = stmt.query_map([&patron], |row| {
        Ok(Versiculo { libro: row.get(0)?, capitulo: row.get(1)?, versiculo: row.get(2)?, texto: row.get(3)?, book_number: row.get(4)? })
    }).unwrap().filter_map(|v| v.ok()).collect();
    
    env.new_string(serde_json::to_string(&resultados).unwrap()).unwrap().into_raw()
}

#[no_mangle]
pub extern "system" fn Java_com_Bridge_Keeper24_biblia_data_BibliaDatabase_getVersiculoDelDia(mut env: JNIEnv, _class: JClass) -> jstring {
    let db = DB.lock().unwrap();
    let conn = db.as_ref().unwrap();
    let dia = (SystemTime::now().duration_since(UNIX_EPOCH).unwrap().as_secs() / 86400) % 365;
    let mut stmt = conn.prepare("SELECT l.long_name, v.capitulo, v.versiculo, v.texto, v.book_number FROM versiculos v JOIN libros l ON v.book_number = l.book_number WHERE v.id = (SELECT id FROM versiculos ORDER BY RANDOM LIMIT 1 OFFSET ?)").unwrap();
    
    let v: Option<Versiculo> = stmt.query_row([&dia], |row| Ok(Versiculo { libro: row.get(0)?, capitulo: row.get(1)?, versiculo: row.get(2)?, texto: row.get(3)?, book_number: row.get(4)? })).ok();
    env.new_string(if let Some(val) = v { serde_json::to_string(&val).unwrap() } else { "null".to_string() }).unwrap().into_raw()
}

#[no_mangle]
pub extern "system" fn Java_com_Bridge_Keeper24_biblia_data_BibliaDatabase_agregarFavorito(_env: JNIEnv, _class: JClass, book_number: jint, capitulo: jint, versiculo: jint, es_capitulo: jint) {
    let db = DB.lock().unwrap();
    db.as_ref().unwrap().execute("INSERT INTO favoritos (book_number, capitulo, versiculo, es_capitulo) VALUES (?, ?, ?, ?)", [&book_number, &capitulo, &versiculo, &es_capitulo]).unwrap();
}

#[no_mangle]
pub extern "system" fn Java_com_Bridge_Keeper24_biblia_data_BibliaDatabase_eliminarFavorito(_env: JNIEnv, _class: JClass, book_number: jint, capitulo: jint, versiculo: jint) {
    let db = DB.lock().unwrap();
    db.as_ref().unwrap().execute("DELETE FROM favoritos WHERE book_number = ? AND capitulo = ? AND versiculo = ?", [&book_number, &capitulo, &versiculo]).unwrap();
}

#[no_mangle]
pub extern "system" fn Java_com_Bridge_Keeper24_biblia_data_BibliaDatabase_obtenerFavoritos(mut env: JNIEnv, _class: JClass) -> jstring {
    let db = DB.lock().unwrap();
    let conn = db.as_ref().unwrap();
    #[derive(Serialize)] struct Fav { libro: String, capitulo: i32, versiculo: i32, texto: String, book_number: i32, es_capitulo: bool }
    let mut stmt = conn.prepare("SELECT l.long_name, f.capitulo, f.versiculo, v.texto, f.book_number, f.es_capitulo FROM favoritos f JOIN libros l ON f.book_number = l.book_number LEFT JOIN versiculos v ON f.book_number = v.book_number AND f.capitulo = v.capitulo AND f.versiculo = v.versiculo ORDER BY f.fecha DESC").unwrap();
    let favs: Vec<Fav> = stmt.query_map([], |row| Ok(Fav { libro: row.get(0)?, capitulo: row.get(1)?, versiculo: row.get(2)?, texto: row.get::<_, Option<String>>(3)?.unwrap_or_default(), book_number: row.get(4)?, es_capitulo: row.get::<_, i32>(5)? == 1 })).unwrap().filter_map(|v| v.ok()).collect();
    env.new_string(serde_json::to_string(&favs).unwrap()).unwrap().into_raw()
}

#[no_mangle]
pub extern "system" fn Java_com_Bridge_Keeper24_biblia_data_BibliaDatabase_guardarUltimoLeido(_env: JNIEnv, _class: JClass, book_number: jint, capitulo: jint) {
    let db = DB.lock().unwrap();
    db.as_ref().unwrap().execute("INSERT OR REPLACE INTO ultimo_leido (id, book_number, capitulo, fecha) VALUES (1, ?, ?, CURRENT_TIMESTAMP)", [&book_number, &capitulo]).unwrap();
}

#[no_mangle]
pub extern "system" fn Java_com_Bridge_Keeper24_biblia_data_BibliaDatabase_obtenerUltimoLeido(mut env: JNIEnv, _class: JClass) -> jstring {
    let db = DB.lock().unwrap();
    let conn = db.as_ref().unwrap();
    #[derive(Serialize)] struct Ultimo { libro: String, capitulo: i32, book_number: i32 }
    let u: Option<Ultimo> = conn.query_row("SELECT l.long_name, ul.capitulo, ul.book_number FROM ultimo_leido ul JOIN libros l ON ul.book_number = l.book_number WHERE ul.id = 1", [], |row| Ok(Ultimo { libro: row.get(0)?, capitulo: row.get(1)?, book_number: row.get(2)? })).ok();
    env.new_string(if let Some(val) = u { serde_json::to_string(&val).unwrap() } else { "null".to_string() }).unwrap().into_raw()
}

#[no_mangle]
pub extern "system" fn Java_com_Bridge_Keeper24_biblia_data_BibliaDatabase_agregarBookmark(mut env: JNIEnv, _class: JClass, book_number: jint, capitulo: jint, versiculo: jint, nota: JString) {
    let nota_str: String = env.get_string(&nota).unwrap().into();
    let db = DB.lock().unwrap();
    db.as_ref().unwrap().execute("INSERT INTO bookmarks (book_number, capitulo, versiculo, nota) VALUES (?, ?, ?, ?)", [&book_number, &capitulo, &versiculo, &nota_str]).unwrap();
}

#[no_mangle]
pub extern "system" fn Java_com_Bridge_Keeper24_biblia_data_BibliaDatabase_eliminarBookmark(_env: JNIEnv, _class: JClass, id: jint) {
    let db = DB.lock().unwrap();
    db.as_ref().unwrap().execute("DELETE FROM bookmarks WHERE id = ?", [&id]).unwrap();
}

#[no_mangle]
pub extern "system" fn Java_com_Bridge_Keeper24_biblia_data_BibliaDatabase_obtenerBookmarks(mut env: JNIEnv, _class: JClass) -> jstring {
    let db = DB.lock().unwrap();
    let conn = db.as_ref().unwrap();
    #[derive(Serialize)] struct Mark { id: i32, libro: String, capitulo: i32, versiculo: i32, texto: String, nota: String, book_number: i32 }
    let mut stmt = conn.prepare("SELECT b.id, l.long_name, b.capitulo, b.versiculo, v.texto, b.nota, b.book_number FROM bookmarks b JOIN libros l ON b.book_number = l.book_number LEFT JOIN versiculos v ON b.book_number = v.book_number AND b.capitulo = v.capitulo AND b.versiculo = v.versiculo ORDER BY b.fecha DESC").unwrap();
    let marks: Vec<Mark> = stmt.query_map([], |row| Ok(Mark { id: row.get(0)?, libro: row.get(1)?, capitulo: row.get(2)?, versiculo: row.get(3)?, texto: row.get::<_, Option<String>>(4)?.unwrap_or_default(), nota: row.get(5)?, book_number: row.get(6)? })).unwrap().filter_map(|v| v.ok()).collect();
    env.new_string(serde_json::to_string(&marks).unwrap()).unwrap().into_raw()
}

#[no_mangle]
pub extern "system" fn Java_com_Bridge_Keeper24_biblia_data_BibliaDatabase_esFavorito(_env: JNIEnv, _class: JClass, book_number: jint, capitulo: jint, versiculo: jint) -> jint {
    let db = DB.lock().unwrap();
    db.as_ref().unwrap().query_row("SELECT COUNT(*) FROM favoritos WHERE book_number = ? AND capitulo = ? AND versiculo = ?", [&book_number, &capitulo, &versiculo], |row| row.get(0)).unwrap_or(0)
}
