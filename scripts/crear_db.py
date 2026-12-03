import csv
import sqlite3
import re
import os

DB_NAME = "biblia_rv1960.db"
BOOKS_CSV = "books.csv"
VERSES_CSV = "verses.csv"

def crear_base_de_datos():
    if os.path.exists(DB_NAME):
        os.remove(DB_NAME)
        
    conn = sqlite3.connect(DB_NAME)
    cursor = conn.cursor()
    
    cursor.execute('''
        CREATE TABLE libros (
            book_number INTEGER PRIMARY KEY,
            short_name TEXT NOT NULL,
            long_name TEXT NOT NULL,
            color TEXT NOT NULL
        )
    ''')
    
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
    
    conn.commit()
    return conn

def es_numero(texto):
    """Verifica si un string puede convertirse a entero"""
    try:
        int(texto)
        return True
    except (ValueError, TypeError):
        return False

def procesar_libros(conn):
    cursor = conn.cursor()
    print("📖 Procesando libros...")
    
    with open(BOOKS_CSV, 'r', encoding='utf-8') as f:
        contenido = f.read()
        
    # Intentar leer como CSV estándar
    filas = []
    reader = csv.reader(contenido.splitlines())
    for row in reader:
        if len(row) >= 4:
            filas.append(row)
            
    # Si el archivo vino todo concatenado, usar Regex
    if len(filas) <= 2:
        filas = re.findall(r'(#\w{6}),(\d+),([^,]+),([^#]+)', contenido)
        
    contador = 0
    for fila in filas:
        # Detectar y omitir fila de encabezado
        if len(fila) >= 4:
            color, book_num, short_name, long_name = fila[0], fila[1], fila[2], fila[3]
            
            # Si book_num no es un número, es probable que sea el encabezado
            if not es_numero(book_num):
                print(f"   ⏭️ Omitiendo encabezado: {fila}")
                continue
                
            long_name = long_name.strip()
            
            # Validar que color tenga formato correcto
            if not color.startswith('#'):
                print(f"   ⚠️ Fila con formato inesperado, omitiendo: {fila}")
                continue
                
            cursor.execute(
                "INSERT INTO libros (book_number, short_name, long_name, color) VALUES (?, ?, ?, ?)",
                (int(book_num), short_name, long_name, color)
            )
            contador += 1
            
    conn.commit()
    print(f"   ✅ {contador} libros insertados correctamente.")

def procesar_versiculos(conn):
    cursor = conn.cursor()
    print("📜 Procesando versículos...")
    contador = 0
    
    with open(VERSES_CSV, 'r', encoding='utf-8') as f:
        reader = csv.reader(f)
        for row in reader:
            if len(row) >= 4:
                book_num, capitulo, versiculo, texto = row[0], row[1], row[2], row[3]
                
                # Omitir fila de encabezado si existe
                if not es_numero(book_num):
                    print(f"   ⏭️ Omitiendo encabezado en versículos: {row}")
                    continue
                    
                try:
                    cursor.execute(
                        "INSERT INTO versiculos (book_number, capitulo, versiculo, texto) VALUES (?, ?, ?, ?)",
                        (int(book_num), int(capitulo), int(versiculo), texto)
                    )
                    contador += 1
                    
                    if contador % 5000 == 0:
                        conn.commit()
                except ValueError as e:
                    print(f"   ⚠️ Error en fila, omitiendo: {row[:50]}... - {e}")
                    continue
                    
    conn.commit()
    print(f"   ✅ {contador} versículos insertados correctamente.")

def optimizar_base_de_datos(conn):
    print("⚙️ Optimizando base de datos...")
    conn.execute("VACUUM")
    conn.execute("ANALYZE")
    print("   ✅ Base de datos optimizada.")

if __name__ == "__main__":
    print("🚀 Iniciando creación de la Biblia RV1960...\n")
    
    if not os.path.exists(BOOKS_CSV) or not os.path.exists(VERSES_CSV):
        print("❌ Error: No se encontraron 'books.csv' o 'verses.csv'.")
        exit(1)
        
    conn = crear_base_de_datos()
    procesar_libros(conn)
    procesar_versiculos(conn)
    optimizar_base_de_datos(conn)
    conn.close()
    
    tamano_mb = os.path.getsize(DB_NAME) / (1024 * 1024)
    print(f"\n📦 ¡ÉXITO! Base de datos generada: {DB_NAME}")
    print(f"📏 Tamaño final: {tamano_mb:.2f} MB")
