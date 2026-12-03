import csv
import sqlite3
import re
import os

DB_NAME = "biblia_rv1960.db"
BOOKS_CSV = "books.csv"
VERSES_CSV = "verses.csv"

def crear_base_de_datos():
    # Eliminar DB anterior si existe para empezar limpio
    if os.path.exists(DB_NAME):
        os.remove(DB_NAME)
        
    conn = sqlite3.connect(DB_NAME)
    cursor = conn.cursor()
    
    # 1. Crear tabla de libros (metadatos)
    cursor.execute('''
        CREATE TABLE libros (
            book_number INTEGER PRIMARY KEY,
            short_name TEXT NOT NULL,
            long_name TEXT NOT NULL,
            color TEXT NOT NULL
        )
    ''')
    
    # 2. Crear tabla de versículos
    cursor.execute('''
        CREATE TABLE versiculos (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            book_number INTEGER NOT NULL,
            capitulo INTEGER NOT NULL,
            versiculo INTEGER NOT NULL,
            texto TEXT NOT NULL,
            FOREIGN KEY (book_number) REFERENCES libros(book_number)
        )
    ''')
    
    # 3. Crear índices para búsquedas ultra-rápidas (Clave para Android 15)
    cursor.execute('CREATE INDEX idx_versiculos_book_chap ON versiculos(book_number, capitulo)')
    cursor.execute('CREATE INDEX idx_versiculos_texto ON versiculos(texto)')
    
    conn.commit()
    return conn

def procesar_libros(conn):
    cursor = conn.cursor()
    print("📖 Procesando libros...")
    
    with open(BOOKS_CSV, 'r', encoding='utf-8') as f:
        contenido = f.read()
        
    # Intentar leer como CSV estándar primero
    filas = []
    reader = csv.reader(contenido.splitlines())
    for row in reader:
        if len(row) >= 4:
            filas.append(row)
            
    # Si el archivo vino todo concatenado en una sola línea (como en tu vista previa), 
    # usamos Regex para separarlo correctamente por el patrón de color (#xxxxxx)
    if len(filas) <= 2:
        filas = re.findall(r'(#\w{6}),(\d+),([^,]+),([^#]+)', contenido)
        
    for fila in filas:
        color, book_num, short_name, long_name = fila
        long_name = long_name.strip() # Limpiar espacios o saltos de línea residuales
        cursor.execute(
            "INSERT INTO libros (book_number, short_name, long_name, color) VALUES (?, ?, ?, ?)",
            (int(book_num), short_name, long_name, color)
        )
    conn.commit()
    print(f"   ✅ {len(filas)} libros insertados correctamente.")

def procesar_versiculos(conn):
    cursor = conn.cursor()
    print("📜 Procesando versículos (esto puede tomar unos segundos)...")
    contador = 0
    
    with open(VERSES_CSV, 'r', encoding='utf-8') as f:
        reader = csv.reader(f)
        for row in reader:
            if len(row) >= 4:
                book_num = int(row[0])
                capitulo = int(row[1])
                versiculo = int(row[2])
                texto = row[3] # Aquí se guardan los tags <S>numero</S> intactos
                
                cursor.execute(
                    "INSERT INTO versiculos (book_number, capitulo, versiculo, texto) VALUES (?, ?, ?, ?)",
                    (book_num, capitulo, versiculo, texto)
                )
                contador += 1
                
                # Commit en bloques de 5000 para no saturar la memoria RAM
                if contador % 5000 == 0:
                    conn.commit()
                    
    conn.commit()
    print(f"   ✅ {contador} versículos insertados correctamente.")

def optimizar_base_de_datos(conn):
    print("⚙️ Optimizando base de datos (VACUUM y ANALYZE)...")
    conn.execute("VACUUM")      # Elimina espacio vacío y desfragmenta
    conn.execute("ANALYZE")     # Actualiza estadísticas para el motor de consultas
    print("   ✅ Base de datos optimizada y lista para producción.")

if __name__ == "__main__":
    print("🚀 Iniciando creación de la Biblia RV1960 (con Strong)...\n")
    
    if not os.path.exists(BOOKS_CSV) or not os.path.exists(VERSES_CSV):
        print("❌ Error: No se encontraron 'books.csv' o 'verses.csv' en esta carpeta.")
        exit(1)
        
    conn = crear_base_de_datos()
    procesar_libros(conn)
    procesar_versiculos(conn)
    optimizar_base_de_datos(conn)
    conn.close()
    
    tamano_mb = os.path.getsize(DB_NAME) / (1024 * 1024)
    print(f"\n📦 ¡ÉXITO! Base de datos generada: {DB_NAME}")
    print(f"📏 Tamaño final: {tamano_mb:.2f} MB")
