use jni::JNIEnv;
use jni::objects::{JClass, JString};
use jni::sys::{jstring, jint};
use rusqlite::Connection;
use serde::{Deserialize, Serialize};
use std::sync::Mutex;
use std::time::{SystemTime, UNIX_EPOCH};

#[derive(Serialize, Deserialize, Debug)]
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
pub extern "system" fn Java_com_bridgekeeper_biblia_data_BibliaDatabase_initDb(
    mut env: JNIEnv,
    _class: JClass,
    db_path: JString,
) {
    let path: String = env.get_string(&db_path).expect("Error al obtener path").into();
    
    let conn = Connection::open(&path).expect("Error al abrir DB");
    
    conn.execute_batch(
        "CREATE TABLE IF NOT EXISTS favoritos (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            book_number INTEGER NOT NULL,
            capitulo INTEGER,
            versiculo INTEGER,
            es_capitulo INTEGER NOT NULL,
            fecha_creacion TEXT DEFAULT CURRENT_TIMESTAMP
        );
        CREATE INDEX IF NOT EXISTS idx_favoritos_book ON favoritos(book_number, capitulo, versiculo);
        
        CREATE TABLE IF NOT EXISTS bookmarks (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            book_number INTEGER NOT NULL,
            capitulo INTEGER NOT NULL,
            versiculo INTEGER NOT NULL,
            nota TEXT,
            fecha_creacion TEXT DEFAULT CURRENT_TIMESTAMP
        );
        CREATE INDEX IF NOT EXISTS idx_bookmarks ON bookmarks(book_number, capitulo);
        
        CREATE TABLE IF NOT EXISTS ultimo_leido (
            id INTEGER PRIMARY KEY CHECK (id = 1),
            book_number INTEGER NOT NULL,
            capitulo INTEGER NOT NULL,
            fecha_lectura TEXT DEFAULT CURRENT_TIMESTAMP
        );
        
        CREATE INDEX IF NOT EXISTS idx_versiculos_book_chap ON versiculos(book_number, capitulo);
        CREATE INDEX IF NOT EXISTS idx_versiculos_texto ON versiculos(texto);"
    ).expect("Error al crear tablas/índices");
    
    let mut db = DB.lock().unwrap();
    *db = Some(conn);
}

#[no_mangle]
pub extern "system" fn Java_com_bridgekeeper_biblia_data_BibliaDatabase_getCapitulo(
    mut env: JNIEnv,
    _class: JClass,
    book_number: jint,
    capitulo: jint,
) -> jstring {
    let db = DB.lock().unwrap();
    let conn = db.as_ref().expect("DB no inicializada");
    
    let mut stmt = conn.prepare(
        "SELECT l.long_name, v.versiculo, v.texto, v.book_number
         FROM versiculos v 
         JOIN libros l ON v.book_number = l.book_number 
         WHERE v.book_number = ? AND v.capitulo = ? 
         ORDER BY v.versiculo"
    ).unwrap();
    
    let versiculos: Vec<Versiculo> = stmt.query_map([&book_number, &capitulo], |row| {
        Ok(Versiculo {
            libro: row.get(0)?,
            capitulo,
            versiculo: row.get(1)?,
            texto: row.get(2)?,
            book_number: row.get(3)?,
        })
    }).unwrap().filter_map(|v| v.ok()).collect();
    
    let json = serde_json::to_string(&versiculos).unwrap();
    env.new_string(json).expect("Error al crear string").into_raw()
}

#[no_mangle]
pub extern "system" fn Java_com_bridgekeeper_biblia_data_BibliaDatabase_buscarTexto(
    mut env: JNIEnv,
    _class: JClass,
    texto_busqueda: JString,
) -> jstring {
    let texto: String = env.get_string(&texto_busqueda).expect("Error").into();
    let patron = format!("%{}%", texto);
    
    let db = DB.lock().unwrap();
    let conn = db.as_ref().expect("DB no inicializada");
    
    let mut stmt = conn.prepare(
        "SELECT l.long_name, v.capitulo, v.versiculo, v.texto, v.book_number
         FROM versiculos v 
         JOIN libros l ON v.book_number = l.book_number
         WHERE v.texto LIKE ? 
         LIMIT 100"
    ).unwrap();
    
    let resultados: Vec<Versiculo> = stmt.query_map([&patron], |row| {
        Ok(Versiculo {
            libro: row.get(0)?,
            capitulo: row.get(1)?,
            versiculo: row.get(2)?,
            texto: row.get(3)?,
            book_number: row.get(4)?,
        })
    }).unwrap().filter_map(|v| v.ok()).collect();
    
    let json = serde_json::to_string(&resultados).unwrap();
    env.new_string(json).expect("Error al crear string").into_raw()
}

// Versículo del día devocional y determinístico (uno por día)
#[no_mangle]
pub extern "system" fn Java_com_bridgekeeper_biblia_data_BibliaDatabase_getVersiculoDelDia(
    mut env: JNIEnv,
    _class: JClass,
) -> jstring {
    let db = DB.lock().unwrap();
    let conn = db.as_ref().expect("DB no inicializada");
    
    // Calcular día del año de forma determinística
    let ahora = SystemTime::now().duration_since(UNIX_EPOCH).unwrap().as_secs();
    let dia_del_anio = (ahora / 86400) % 366;
    
    // Libros devocionales (Salmos, Proverbios, Evangelios, etc.)
    // Usamos un hash simple para seleccionar el libro devocional del día
    let libros_devocionales = [
        230, // Salmos
        240, // Proverbios
        470, // Mateo
        480, // Marcos
        490, // Lucas
        500, // Juan
        520, // Romanos
        580, // Filipenses
        600, // 1 Pedro
        620, // 1 Juan
    ];
    
    let libro_idx = dia_del_anio as usize % libros_devocionales.len();
    let book_number = libros_devocionales[libro_idx];
    
    // Seleccionar versículo determinístico basado en el día
    let versiculo_idx = dia_del_anio % 150 + 1; // Entre 1 y 150
    
    let mut stmt = conn.prepare(
        "SELECT l.long_name, v.capitulo, v.versiculo, v.texto, v.book_number
         FROM versiculos v 
         JOIN libros l ON v.book_number = l.book_number
         WHERE v.book_number = ? AND v.versiculo = ?
         LIMIT 1"
    ).unwrap();
    
    let versiculo: Option<Versiculo> = stmt.query_row([&book_number, &versiculo_idx], |row| {
        Ok(Versiculo {
            libro: row.get(0)?,
            capitulo: row.get(1)?,
            versiculo: row.get(2)?,
            texto: row.get(3)?,
            book_number: row.get(4)?,
        })
    }).ok();
    
    let json = if let Some(v) = versiculo {
        serde_json::to_string(&v).unwrap()
    } else {
        "null".to_string()
    };
    
    env.new_string(json).expect("Error al crear string").into_raw()
}

#[no_mangle]
pub extern "system" fn Java_com_bridgekeeper_biblia_data_BibliaDatabase_agregarFavorito(
    _env: JNIEnv,
    _class: JClass,
    book_number: jint,
    capitulo: jint,
    versiculo: jint,
    es_capitulo: jint,
) {
    let db = DB.lock().unwrap();
    let conn = db.as_ref().expect("DB no inicializada");
    
    conn.execute(
        "INSERT INTO favoritos (book_number, capitulo, versiculo, es_capitulo) VALUES (?1, ?2, ?3, ?4)",
        rusqlite::params![book_number, capitulo, versiculo, es_capitulo],
    ).expect("Error al agregar favorito");
}

#[no_mangle]
pub extern "system" fn Java_com_bridgekeeper_biblia_data_BibliaDatabase_eliminarFavorito(
    _env: JNIEnv,
    _class: JClass,
    book_number: jint,
    capitulo: jint,
    versiculo: jint,
) {
    let db = DB.lock().unwrap();
    let conn = db.as_ref().expect("DB no inicializada");
    
    conn.execute(
        "DELETE FROM favoritos WHERE book_number = ?1 AND capitulo = ?2 AND versiculo = ?3",
        rusqlite::params![book_number, capitulo, versiculo],
    ).expect("Error al eliminar favorito");
}

#[no_mangle]
pub extern "system" fn Java_com_bridgekeeper_biblia_data_BibliaDatabase_obtenerFavoritos(
    mut env: JNIEnv,
    _class: JClass,
) -> jstring {
    let db = DB.lock().unwrap();
    let conn = db.as_ref().expect("DB no inicializada");
    
    let mut stmt = conn.prepare(
        "SELECT l.long_name, f.capitulo, f.versiculo, COALESCE(v.texto,''), f.book_number, f.es_capitulo
         FROM favoritos f
         JOIN libros l ON f.book_number = l.book_number
         LEFT JOIN versiculos v ON f.book_number = v.book_number AND f.capitulo = v.capitulo AND f.versiculo = v.versiculo
         ORDER BY f.fecha_creacion DESC"
    ).unwrap();
    
    #[derive(Serialize)]
    struct Favorito {
        libro: String,
        capitulo: i32,
        versiculo: i32,
        texto: String,
        book_number: i32,
        es_capitulo: bool,
    }
    
    let favoritos: Vec<Favorito> = stmt.query_map([], |row| {
        Ok(Favorito {
            libro: row.get(0)?,
            capitulo: row.get(1)?,
            versiculo: row.get(2)?,
            texto: row.get(3)?,
            book_number: row.get(4)?,
            es_capitulo: row.get::<_, i32>(5)? == 1,
        })
    }).unwrap().filter_map(|v| v.ok()).collect();
    
    let json = serde_json::to_string(&favoritos).unwrap();
    env.new_string(json).expect("Error al crear string").into_raw()
}

#[no_mangle]
pub extern "system" fn Java_com_bridgekeeper_biblia_data_BibliaDatabase_guardarUltimoLeido(
    _env: JNIEnv,
    _class: JClass,
    book_number: jint,
    capitulo: jint,
) {
    let db = DB.lock().unwrap();
    let conn = db.as_ref().expect("DB no inicializada");
    
    conn.execute(
        "INSERT OR REPLACE INTO ultimo_leido (id, book_number, capitulo, fecha_lectura) 
         VALUES (1, ?1, ?2, CURRENT_TIMESTAMP)",
        rusqlite::params![book_number, capitulo],
    ).expect("Error al guardar último leído");
}

#[no_mangle]
pub extern "system" fn Java_com_bridgekeeper_biblia_data_BibliaDatabase_obtenerUltimoLeido(
    mut env: JNIEnv,
    _class: JClass,
) -> jstring {
    let db = DB.lock().unwrap();
    let conn = db.as_ref().expect("DB no inicializada");
    
    let mut stmt = conn.prepare(
        "SELECT l.long_name, ul.capitulo, ul.book_number
         FROM ultimo_leido ul
         JOIN libros l ON ul.book_number = l.book_number
         WHERE ul.id = 1"
    ).unwrap();
    
    #[derive(Serialize)]
    struct UltimoLeido {
        libro: String,
        capitulo: i32,
        book_number: i32,
    }
    
    let ultimo: Option<UltimoLeido> = stmt.query_row([], |row| {
        Ok(UltimoLeido {
            libro: row.get(0)?,
            capitulo: row.get(1)?,
            book_number: row.get(2)?,
        })
    }).ok();
    
    let json = if let Some(u) = ultimo {
        serde_json::to_string(&u).unwrap()
    } else {
        "null".to_string()
    };
    
    env.new_string(json).expect("Error al crear string").into_raw()
}

#[no_mangle]
pub extern "system" fn Java_com_bridgekeeper_biblia_data_BibliaDatabase_agregarBookmark(
    mut env: JNIEnv,
    _class: JClass,
    book_number: jint,
    capitulo: jint,
    versiculo: jint,
    nota: JString,
) {
    let nota_str: String = env.get_string(&nota).expect("Error").into();
    let db = DB.lock().unwrap();
    let conn = db.as_ref().expect("DB no inicializada");
    
    conn.execute(
        "INSERT INTO bookmarks (book_number, capitulo, versiculo, nota) VALUES (?1, ?2, ?3, ?4)",
        rusqlite::params![book_number, capitulo, versiculo, nota_str],
    ).expect("Error al agregar bookmark");
}

#[no_mangle]
pub extern "system" fn Java_com_bridgekeeper_biblia_data_BibliaDatabase_eliminarBookmark(
    _env: JNIEnv,
    _class: JClass,
    id: jint,
) {
    let db = DB.lock().unwrap();
    let conn = db.as_ref().expect("DB no inicializada");
    
    conn.execute("DELETE FROM bookmarks WHERE id = ?1", rusqlite::params![id])
        .expect("Error al eliminar bookmark");
}

#[no_mangle]
pub extern "system" fn Java_com_bridgekeeper_biblia_data_BibliaDatabase_obtenerBookmarks(
    mut env: JNIEnv,
    _class: JClass,
) -> jstring {
    let db = DB.lock().unwrap();
    let conn = db.as_ref().expect("DB no inicializada");
    
    let mut stmt = conn.prepare(
        "SELECT b.id, l.long_name, b.capitulo, b.versiculo, COALESCE(v.texto,''), b.nota, b.book_number
         FROM bookmarks b
         JOIN libros l ON b.book_number = l.book_number
         LEFT JOIN versiculos v ON b.book_number = v.book_number AND b.capitulo = v.capitulo AND b.versiculo = v.versiculo
         ORDER BY b.fecha_creacion DESC"
    ).unwrap();
    
    #[derive(Serialize)]
    struct Bookmark {
        id: i32,
        libro: String,
        capitulo: i32,
        versiculo: i32,
        texto: String,
        nota: String,
        book_number: i32,
    }
    
    let bookmarks: Vec<Bookmark> = stmt.query_map([], |row| {
        Ok(Bookmark {
            id: row.get(0)?,
            libro: row.get(1)?,
            capitulo: row.get(2)?,
            versiculo: row.get(3)?,
            texto: row.get(4)?,
            nota: row.get(5)?,
            book_number: row.get(6)?,
        })
    }).unwrap().filter_map(|v| v.ok()).collect();
    
    let json = serde_json::to_string(&bookmarks).unwrap();
    env.new_string(json).expect("Error al crear string").into_raw()
}

#[no_mangle]
pub extern "system" fn Java_com_bridgekeeper_biblia_data_BibliaDatabase_esFavorito(
    _env: JNIEnv,
    _class: JClass,
    book_number: jint,
    capitulo: jint,
    versiculo: jint,
) -> jint {
    let db = DB.lock().unwrap();
    let conn = db.as_ref().expect("DB no inicializada");
    
    let count: i32 = conn.query_row(
        "SELECT COUNT(*) FROM favoritos WHERE book_number = ?1 AND capitulo = ?2 AND versiculo = ?3",
        rusqlite::params![book_number, capitulo, versiculo],
        |row| row.get(0),
    ).unwrap_or(0);
    
    count
}

#[no_mangle]
pub extern "system" fn Java_com_bridgekeeper_biblia_data_BibliaDatabase_getLibros(
    mut env: JNIEnv,
    _class: JClass,
) -> jstring {
    let db = DB.lock().unwrap();
    let conn = db.as_ref().expect("DB no inicializada");

    let mut stmt = conn.prepare(
        "SELECT book_number, long_name, color FROM libros ORDER BY book_number"
    ).unwrap();

    #[derive(Serialize)]
    struct Libro {
        book_number: i32,
        nombre: String,
        color: String,
    }

    let libros: Vec<Libro> = stmt.query_map([], |row| {
        Ok(Libro {
            book_number: row.get(0)?,
            nombre: row.get(1)?,
            color: row.get(2)?,
        })
    }).unwrap().filter_map(|v| v.ok()).collect();

    let json = serde_json::to_string(&libros).unwrap();
    env.new_string(json).expect("Error al crear string").into_raw()
                   }
