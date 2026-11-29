// android.database.sqlite on macOS's libsqlite3: the natives of SQLiteConnection, CursorWindow,
// SQLiteRawStatement, SQLiteGlobal and SQLiteDebug.
//
// The Java side is AOSP's (lanej/framework/src/android/database, Apache-2.0); this file is our
// own implementation of the natives it declares, with AOSP's behaviour: the same exception
// classes for each SQLite result code, the same paging rules for filling a CursorWindow, and the
// same field conversions when reading one. A CursorWindow here is an in-process row store
// capped at its requested size (Android's is a shared-memory block, for crossing processes).

#import <CoreFoundation/CoreFoundation.h>
#include <jni.h>
#include <sqlite3.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <unistd.h>

#include <algorithm>
#include <climits>
#include <string>
#include <vector>

#include "denizen_launcher.h"

namespace {

JavaVM* gSqliteVm = nullptr;

// SQLiteDatabase open flags (the bits SQLiteConnection passes to nativeOpen).
constexpr int kOpenReadOnly = 0x00000001;
constexpr int kCreateIfNecessary = 0x10000000;
constexpr int kBusyTimeoutMs = 2500;  // as AOSP's SQLiteConnection

JNIEnv* CurrentEnv() {
  JNIEnv* env = nullptr;
  gSqliteVm->GetEnv(reinterpret_cast<void**>(&env), JNI_VERSION_1_6);
  return env;
}

void Throw(JNIEnv* env, const char* cls, const std::string& message) {
  if (env->ExceptionCheck()) return;  // the first exception wins, as in AOSP
  jclass c = env->FindClass(cls);
  if (c != nullptr) env->ThrowNew(c, message.c_str());
}

const char* ErrorName(int code) {
  switch (code & 0xff) {
    case SQLITE_ERROR: return "SQLITE_ERROR";
    case SQLITE_PERM: return "SQLITE_PERM";
    case SQLITE_ABORT: return "SQLITE_ABORT";
    case SQLITE_BUSY: return "SQLITE_BUSY";
    case SQLITE_LOCKED: return "SQLITE_LOCKED";
    case SQLITE_NOMEM: return "SQLITE_NOMEM";
    case SQLITE_READONLY: return "SQLITE_READONLY";
    case SQLITE_INTERRUPT: return "SQLITE_INTERRUPT";
    case SQLITE_IOERR: return "SQLITE_IOERR";
    case SQLITE_CORRUPT: return "SQLITE_CORRUPT";
    case SQLITE_FULL: return "SQLITE_FULL";
    case SQLITE_CANTOPEN: return "SQLITE_CANTOPEN";
    case SQLITE_CONSTRAINT: return "SQLITE_CONSTRAINT";
    case SQLITE_MISMATCH: return "SQLITE_MISMATCH";
    case SQLITE_MISUSE: return "SQLITE_MISUSE";
    case SQLITE_RANGE: return "SQLITE_RANGE";
    case SQLITE_NOTADB: return "SQLITE_NOTADB";
    case SQLITE_TOOBIG: return "SQLITE_TOOBIG";
    case SQLITE_DONE: return "SQLITE_DONE";
    default: return nullptr;
  }
}

// AOSP's throw_sqlite3_exception: one exception class per primary result code, the SQLite
// message with its code, then the caller's message.
void ThrowSqlite(JNIEnv* env, int errcode, const char* sqliteMessage, const char* message) {
  const char* cls;
  switch (errcode & 0xff) {
    case SQLITE_IOERR: cls = "android/database/sqlite/SQLiteDiskIOException"; break;
    case SQLITE_CORRUPT:
    case SQLITE_NOTADB: cls = "android/database/sqlite/SQLiteDatabaseCorruptException"; break;
    case SQLITE_CONSTRAINT: cls = "android/database/sqlite/SQLiteConstraintException"; break;
    case SQLITE_ABORT: cls = "android/database/sqlite/SQLiteAbortException"; break;
    case SQLITE_DONE:
      cls = "android/database/sqlite/SQLiteDoneException";
      sqliteMessage = nullptr;  // irrelevant here, as in AOSP
      break;
    case SQLITE_FULL: cls = "android/database/sqlite/SQLiteFullException"; break;
    case SQLITE_MISUSE: cls = "android/database/sqlite/SQLiteMisuseException"; break;
    case SQLITE_PERM: cls = "android/database/sqlite/SQLiteAccessPermException"; break;
    case SQLITE_BUSY: cls = "android/database/sqlite/SQLiteDatabaseLockedException"; break;
    case SQLITE_LOCKED: cls = "android/database/sqlite/SQLiteTableLockedException"; break;
    case SQLITE_READONLY: cls = "android/database/sqlite/SQLiteReadOnlyDatabaseException"; break;
    case SQLITE_CANTOPEN: cls = "android/database/sqlite/SQLiteCantOpenDatabaseException"; break;
    case SQLITE_TOOBIG: cls = "android/database/sqlite/SQLiteBlobTooBigException"; break;
    case SQLITE_RANGE: cls = "android/database/sqlite/SQLiteBindOrColumnIndexOutOfRangeException"; break;
    case SQLITE_NOMEM: cls = "android/database/sqlite/SQLiteOutOfMemoryException"; break;
    case SQLITE_MISMATCH: cls = "android/database/sqlite/SQLiteDatatypeMismatchException"; break;
    case SQLITE_INTERRUPT: cls = "android/os/OperationCanceledException"; break;
    default: cls = "android/database/sqlite/SQLiteException"; break;
  }
  std::string text;
  if (sqliteMessage != nullptr) {
    text = sqliteMessage;
    text += " (code " + std::to_string(errcode);
    if (const char* name = ErrorName(errcode)) text += std::string(" ") + name;
    text += ")";
    if (message != nullptr) text += std::string(": ") + message;
  } else if (message != nullptr) {
    text = message;
  }
  Throw(env, cls, text);
}

void ThrowDb(JNIEnv* env, sqlite3* db, const char* message = nullptr) {
  if (db == nullptr) {
    ThrowSqlite(env, SQLITE_OK, nullptr, message != nullptr ? message : "unknown error");
    return;
  }
  ThrowSqlite(env, sqlite3_extended_errcode(db), sqlite3_errmsg(db), message);
}

std::u16string ToU16(JNIEnv* env, jstring s) {
  if (s == nullptr) return std::u16string();
  const jchar* chars = env->GetStringChars(s, nullptr);
  std::u16string out(reinterpret_cast<const char16_t*>(chars), static_cast<size_t>(env->GetStringLength(s)));
  env->ReleaseStringChars(s, chars);
  return out;
}

std::string ToUtf8(JNIEnv* env, jstring s) {
  if (s == nullptr) return std::string();
  const char* chars = env->GetStringUTFChars(s, nullptr);
  std::string out(chars);
  env->ReleaseStringUTFChars(s, chars);
  return out;
}

jstring NewString16(JNIEnv* env, const void* text16, int bytes) {
  return env->NewString(static_cast<const jchar*>(text16), bytes / 2);
}

// ---------------------------------------------------------------- connection

struct Connection {
  sqlite3* db = nullptr;
  int openFlags = 0;
  std::string path;
  std::string label;
  volatile bool canceled = false;
};

Connection* Conn(jlong p) { return reinterpret_cast<Connection*>(p); }
sqlite3_stmt* Stmt(jlong p) { return reinterpret_cast<sqlite3_stmt*>(p); }

// LOCALIZED and UNICODE: primary-strength comparison (case and accents ignored), as AOSP's
// ICU collators; the locale is the current one (LOCALIZED) or none (UNICODE).
int Collate16(void* localized, int len1, const void* s1, int len2, const void* s2) {
  CFStringRef a = CFStringCreateWithCharactersNoCopy(nullptr, static_cast<const UniChar*>(s1), len1 / 2, kCFAllocatorNull);
  CFStringRef b = CFStringCreateWithCharactersNoCopy(nullptr, static_cast<const UniChar*>(s2), len2 / 2, kCFAllocatorNull);
  CFLocaleRef locale = localized != nullptr ? CFLocaleCopyCurrent() : nullptr;
  CFComparisonResult r = CFStringCompareWithOptionsAndLocale(
      a, b, CFRangeMake(0, CFStringGetLength(a)),
      kCFCompareCaseInsensitive | kCFCompareDiacriticInsensitive | kCFCompareLocalized | kCFCompareNonliteral, locale);
  if (locale != nullptr) CFRelease(locale);
  CFRelease(a);
  CFRelease(b);
  return r == kCFCompareLessThan ? -1 : r == kCFCompareGreaterThan ? 1 : 0;
}

int ProgressHandler(void* p) { return static_cast<Connection*>(p)->canceled ? 1 : 0; }

jlong Connection_open(JNIEnv* env, jclass, jstring pathStr, jint openFlags, jstring labelStr, jboolean enableTrace,
                      jboolean enableProfile, jint lookasideSlotSize, jint lookasideSlotCount) {
  int sqliteFlags;
  if (openFlags & kCreateIfNecessary) {
    sqliteFlags = SQLITE_OPEN_READWRITE | SQLITE_OPEN_CREATE;
  } else if (openFlags & kOpenReadOnly) {
    sqliteFlags = SQLITE_OPEN_READONLY;
  } else {
    sqliteFlags = SQLITE_OPEN_READWRITE;
  }
  std::string path = ToUtf8(env, pathStr);
  std::string label = ToUtf8(env, labelStr);
  sqlite3* db = nullptr;
  int err = sqlite3_open_v2(path.c_str(), &db, sqliteFlags, nullptr);
  if (err != SQLITE_OK) {
    ThrowSqlite(env, err, db != nullptr ? sqlite3_errmsg(db) : "unable to open database file", "Could not open database");
    if (db != nullptr) sqlite3_close(db);
    return 0;
  }
  if (lookasideSlotSize > 0 && lookasideSlotCount > 0) {
    sqlite3_db_config(db, SQLITE_DBCONFIG_LOOKASIDE, nullptr, lookasideSlotSize, lookasideSlotCount);
  }
  // A read/write open of a read-only file succeeds in SQLite; Android reports it.
  if ((sqliteFlags & SQLITE_OPEN_READWRITE) && sqlite3_db_readonly(db, nullptr)) {
    ThrowSqlite(env, SQLITE_READONLY, sqlite3_errmsg(db), "Could not open the database in read/write mode.");
    sqlite3_close(db);
    return 0;
  }
  sqlite3_extended_result_codes(db, 1);
  err = sqlite3_busy_timeout(db, kBusyTimeoutMs);
  if (err != SQLITE_OK) {
    ThrowDb(env, db, "Could not set busy timeout");
    sqlite3_close(db);
    return 0;
  }
  sqlite3_create_collation(db, "UNICODE", SQLITE_UTF16, nullptr, Collate16);
  auto* connection = new Connection();
  connection->db = db;
  connection->openFlags = openFlags;
  connection->path = path;
  connection->label = label;
  return reinterpret_cast<jlong>(connection);
}

void Connection_close(JNIEnv* env, jclass, jlong p, jboolean fast) {
  Connection* connection = Conn(p);
  if (connection == nullptr) return;
  if (fast) sqlite3_db_config(connection->db, SQLITE_DBCONFIG_NO_CKPT_ON_CLOSE, 1, nullptr);
  int err = sqlite3_close(connection->db);
  if (err != SQLITE_OK) {
    // A statement was left unfinalized: report it, as AOSP does, and keep the connection.
    ThrowDb(env, connection->db, "Count not close db.");
    return;
  }
  delete connection;
}

// A Java function a statement calls (registerCustomScalarFunction / AggregateFunction).
struct JavaFunction {
  jobject function;  // global ref: UnaryOperator<String> or BinaryOperator<String>
};

jstring ArgString(JNIEnv* env, sqlite3_value* value) {
  const void* text = sqlite3_value_text16(value);
  return text == nullptr ? nullptr : NewString16(env, text, sqlite3_value_bytes16(value));
}

void ResultString(JNIEnv* env, sqlite3_context* context, jobject result) {
  if (result == nullptr) {
    sqlite3_result_null(context);
    return;
  }
  jstring s = static_cast<jstring>(result);
  const jchar* chars = env->GetStringChars(s, nullptr);
  sqlite3_result_text16(context, chars, env->GetStringLength(s) * 2, SQLITE_TRANSIENT);
  env->ReleaseStringChars(s, chars);
}

void ScalarFunction(sqlite3_context* context, int argc, sqlite3_value** argv) {
  JNIEnv* env = CurrentEnv();
  auto* fn = static_cast<JavaFunction*>(sqlite3_user_data(context));
  jstring arg = argc > 0 ? ArgString(env, argv[0]) : nullptr;
  static jmethodID apply = env->GetMethodID(env->FindClass("java/util/function/Function"), "apply",
                                            "(Ljava/lang/Object;)Ljava/lang/Object;");
  jobject result = env->CallObjectMethod(fn->function, apply, arg);
  if (arg != nullptr) env->DeleteLocalRef(arg);
  if (env->ExceptionCheck()) {
    sqlite3_result_error(context, "Java function threw", -1);  // the Java exception stays pending
    return;
  }
  ResultString(env, context, result);
  if (result != nullptr) env->DeleteLocalRef(result);
}

void AggregateStep(sqlite3_context* context, int argc, sqlite3_value** argv) {
  JNIEnv* env = CurrentEnv();
  auto* fn = static_cast<JavaFunction*>(sqlite3_user_data(context));
  auto** acc = static_cast<jobject*>(sqlite3_aggregate_context(context, sizeof(jobject)));
  if (acc == nullptr) {
    sqlite3_result_error_nomem(context);
    return;
  }
  jstring arg = argc > 0 ? ArgString(env, argv[0]) : nullptr;
  if (*acc == nullptr) {
    *acc = arg != nullptr ? env->NewGlobalRef(arg) : nullptr;
  } else {
    static jmethodID apply = env->GetMethodID(env->FindClass("java/util/function/BiFunction"), "apply",
                                              "(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;");
    jobject next = env->CallObjectMethod(fn->function, apply, *acc, arg);
    env->DeleteGlobalRef(*acc);
    *acc = next != nullptr && !env->ExceptionCheck() ? env->NewGlobalRef(next) : nullptr;
    if (next != nullptr) env->DeleteLocalRef(next);
  }
  if (arg != nullptr) env->DeleteLocalRef(arg);
}

void AggregateFinal(sqlite3_context* context) {
  JNIEnv* env = CurrentEnv();
  auto** acc = static_cast<jobject*>(sqlite3_aggregate_context(context, 0));
  if (acc == nullptr || *acc == nullptr) {
    sqlite3_result_null(context);
    return;
  }
  ResultString(env, context, *acc);
  env->DeleteGlobalRef(*acc);
  *acc = nullptr;
}

void DestroyFunction(void* p) {
  auto* fn = static_cast<JavaFunction*>(p);
  if (JNIEnv* env = CurrentEnv()) env->DeleteGlobalRef(fn->function);
  delete fn;
}

void Connection_registerScalar(JNIEnv* env, jclass, jlong p, jstring name, jobject function) {
  auto* fn = new JavaFunction{env->NewGlobalRef(function)};
  std::string n = ToUtf8(env, name);
  int err = sqlite3_create_function_v2(Conn(p)->db, n.c_str(), 1, SQLITE_UTF16, fn, ScalarFunction, nullptr, nullptr,
                                       DestroyFunction);
  if (err != SQLITE_OK) ThrowDb(env, Conn(p)->db, "Could not register custom function");
}

void Connection_registerAggregate(JNIEnv* env, jclass, jlong p, jstring name, jobject function) {
  auto* fn = new JavaFunction{env->NewGlobalRef(function)};
  std::string n = ToUtf8(env, name);
  int err = sqlite3_create_function_v2(Conn(p)->db, n.c_str(), 1, SQLITE_UTF16, fn, nullptr, AggregateStep,
                                       AggregateFinal, DestroyFunction);
  if (err != SQLITE_OK) ThrowDb(env, Conn(p)->db, "Could not register custom function");
}

void Connection_registerLocalizedCollators(JNIEnv* env, jclass, jlong p, jstring locale) {
  int err = sqlite3_create_collation(Conn(p)->db, "LOCALIZED", SQLITE_UTF16, reinterpret_cast<void*>(1), Collate16);
  if (err != SQLITE_OK) ThrowDb(env, Conn(p)->db, "Could not register localized collator");
}

jlong Connection_prepare(JNIEnv* env, jclass, jlong p, jstring sqlStr) {
  Connection* connection = Conn(p);
  std::u16string sql = ToU16(env, sqlStr);
  sqlite3_stmt* statement = nullptr;
  int err = sqlite3_prepare16_v2(connection->db, sql.data(), static_cast<int>(sql.size() * 2), &statement, nullptr);
  if (err != SQLITE_OK) {
    std::string message = "while compiling: " + ToUtf8(env, sqlStr);
    ThrowDb(env, connection->db, message.c_str());
    return 0;
  }
  return reinterpret_cast<jlong>(statement);
}

void Connection_finalize(JNIEnv*, jclass, jlong, jlong s) { sqlite3_finalize(Stmt(s)); }
jint Connection_parameterCount(JNIEnv*, jclass, jlong, jlong s) { return sqlite3_bind_parameter_count(Stmt(s)); }
jboolean Connection_isReadOnly(JNIEnv*, jclass, jlong, jlong s) { return sqlite3_stmt_readonly(Stmt(s)) != 0; }

// Only for read-only connections running a statement that is not read-only: answering "no"
// keeps AOSP's "might modify the database" error for it.
jboolean Connection_updatesTempOnly(JNIEnv*, jclass, jlong, jlong) { return JNI_FALSE; }

jint Connection_columnCount(JNIEnv*, jclass, jlong, jlong s) { return sqlite3_column_count(Stmt(s)); }

jstring Connection_columnName(JNIEnv* env, jclass, jlong, jlong s, jint index) {
  const void* name = sqlite3_column_name16(Stmt(s), index);
  if (name == nullptr) return nullptr;
  return env->NewString(static_cast<const jchar*>(name), static_cast<jsize>(std::char_traits<char16_t>::length(
                                                             static_cast<const char16_t*>(name))));
}

void CheckBind(JNIEnv* env, jlong p, int err) {
  if (err != SQLITE_OK) ThrowDb(env, Conn(p)->db);
}

void Connection_bindNull(JNIEnv* env, jclass, jlong p, jlong s, jint i) { CheckBind(env, p, sqlite3_bind_null(Stmt(s), i)); }
void Connection_bindLong(JNIEnv* env, jclass, jlong p, jlong s, jint i, jlong v) {
  CheckBind(env, p, sqlite3_bind_int64(Stmt(s), i, v));
}
void Connection_bindDouble(JNIEnv* env, jclass, jlong p, jlong s, jint i, jdouble v) {
  CheckBind(env, p, sqlite3_bind_double(Stmt(s), i, v));
}

void Connection_bindString(JNIEnv* env, jclass, jlong p, jlong s, jint i, jstring v) {
  const jchar* chars = env->GetStringChars(v, nullptr);
  int err = sqlite3_bind_text16(Stmt(s), i, chars, env->GetStringLength(v) * 2, SQLITE_TRANSIENT);
  env->ReleaseStringChars(v, chars);
  CheckBind(env, p, err);
}

void Connection_bindBlob(JNIEnv* env, jclass, jlong p, jlong s, jint i, jbyteArray v) {
  jsize n = env->GetArrayLength(v);
  jbyte* bytes = env->GetByteArrayElements(v, nullptr);
  int err = sqlite3_bind_blob(Stmt(s), i, bytes, n, SQLITE_TRANSIENT);
  env->ReleaseByteArrayElements(v, bytes, JNI_ABORT);
  CheckBind(env, p, err);
}

void Connection_resetAndClear(JNIEnv* env, jclass, jlong p, jlong s) {
  int err = sqlite3_reset(Stmt(s));
  if (err == SQLITE_OK) err = sqlite3_clear_bindings(Stmt(s));
  if (err != SQLITE_OK) ThrowDb(env, Conn(p)->db);
}

// A statement that returns no rows; a PRAGMA may return some, which are skipped.
int ExecuteNonQuery(JNIEnv* env, Connection* connection, sqlite3_stmt* statement, bool isPragma) {
  int err = sqlite3_step(statement);
  if (isPragma) {
    while (err == SQLITE_ROW) err = sqlite3_step(statement);
  }
  if (err == SQLITE_ROW) {
    ThrowSqlite(env, SQLITE_ERROR, nullptr,
                "Queries can be performed using SQLiteDatabase query or rawQuery methods only.");
  } else if (err != SQLITE_DONE) {
    ThrowDb(env, connection->db);
  }
  return err;
}

void Connection_execute(JNIEnv* env, jclass, jlong p, jlong s, jboolean isPragma) {
  ExecuteNonQuery(env, Conn(p), Stmt(s), isPragma);
}

jint Connection_executeForChangedRowCount(JNIEnv* env, jclass, jlong p, jlong s) {
  int err = ExecuteNonQuery(env, Conn(p), Stmt(s), false);
  return err == SQLITE_DONE ? sqlite3_changes(Conn(p)->db) : -1;
}

jlong Connection_executeForLastInsertedRowId(JNIEnv* env, jclass, jlong p, jlong s) {
  int err = ExecuteNonQuery(env, Conn(p), Stmt(s), false);
  return err == SQLITE_DONE && sqlite3_changes(Conn(p)->db) > 0 ? sqlite3_last_insert_rowid(Conn(p)->db) : -1;
}

int ExecuteOneRowQuery(JNIEnv* env, Connection* connection, sqlite3_stmt* statement) {
  int err = sqlite3_step(statement);
  if (err != SQLITE_ROW) ThrowDb(env, connection->db);  // SQLITE_DONE becomes SQLiteDoneException
  return err;
}

jlong Connection_executeForLong(JNIEnv* env, jclass, jlong p, jlong s) {
  int err = ExecuteOneRowQuery(env, Conn(p), Stmt(s));
  if (err == SQLITE_ROW && sqlite3_column_count(Stmt(s)) >= 1) return sqlite3_column_int64(Stmt(s), 0);
  return -1;
}

jstring Connection_executeForString(JNIEnv* env, jclass, jlong p, jlong s) {
  int err = ExecuteOneRowQuery(env, Conn(p), Stmt(s));
  if (err == SQLITE_ROW && sqlite3_column_count(Stmt(s)) >= 1) {
    const void* text = sqlite3_column_text16(Stmt(s), 0);
    if (text != nullptr) return NewString16(env, text, sqlite3_column_bytes16(Stmt(s), 0));
  }
  return nullptr;
}

// The blob in a file only this descriptor reaches (Android uses an ashmem region).
jint Connection_executeForBlobFileDescriptor(JNIEnv* env, jclass, jlong p, jlong s) {
  int err = ExecuteOneRowQuery(env, Conn(p), Stmt(s));
  if (err != SQLITE_ROW || sqlite3_column_count(Stmt(s)) < 1) return -1;
  const void* blob = sqlite3_column_blob(Stmt(s), 0);
  int length = sqlite3_column_bytes(Stmt(s), 0);
  const char* tmp = getenv("TMPDIR");
  std::string templ = std::string(tmp != nullptr && tmp[0] != '\0' ? tmp : "/tmp") + "/denizen-sqlite-blob-XXXXXX";
  std::vector<char> name(templ.begin(), templ.end());
  name.push_back('\0');
  int fd = mkstemp(name.data());
  if (fd < 0) {
    Throw(env, "java/io/IOException", "could not create a file for the blob");
    return -1;
  }
  unlink(name.data());
  const char* bytes = static_cast<const char*>(blob);
  for (int written = 0; written < length;) {
    ssize_t n = write(fd, bytes + written, static_cast<size_t>(length - written));
    if (n <= 0) {
      close(fd);
      Throw(env, "java/io/IOException", "could not write the blob");
      return -1;
    }
    written += static_cast<int>(n);
  }
  lseek(fd, 0, SEEK_SET);
  return fd;
}

// ---------------------------------------------------------------- cursor window

constexpr int kFieldNull = 0, kFieldInteger = 1, kFieldFloat = 2, kFieldString = 3, kFieldBlob = 4;
constexpr size_t kFieldOverhead = 16;  // bytes counted per field slot, against the window's capacity

struct Field {
  int type = kFieldNull;
  int64_t l = 0;
  double d = 0;
  std::u16string text;   // kFieldString
  std::string blob;      // kFieldBlob
};

struct Window {
  std::string name;
  size_t capacity;
  size_t used = 0;
  int numColumns = 0;
  std::vector<std::vector<Field>> rows;
};

Window* Win(jlong p) { return reinterpret_cast<Window*>(p); }

Field* FieldAt(JNIEnv* env, Window* w, jint row, jint column) {
  if (row < 0 || column < 0 || static_cast<size_t>(row) >= w->rows.size() || column >= w->numColumns) {
    char message[160];
    snprintf(message, sizeof(message),
             "Couldn't read row %d, col %d from CursorWindow.  Make sure the Cursor is initialized correctly "
             "before accessing data from it.",
             row, column);
    Throw(env, "java/lang/IllegalStateException", message);
    return nullptr;
  }
  return &w->rows[static_cast<size_t>(row)][static_cast<size_t>(column)];
}

size_t FieldBytes(const Field& f) { return f.text.size() * 2 + f.blob.size(); }

// Replaces a field's content when the window has room for it; false when it is full.
bool Store(Window* w, Field* f, Field value) {
  size_t before = FieldBytes(*f), after = FieldBytes(value);
  if (after > before && w->used + (after - before) > w->capacity) return false;
  w->used = w->used - before + after;
  *f = std::move(value);
  return true;
}

jlong Window_create(JNIEnv* env, jclass, jstring name, jint size) {
  auto* w = new Window();
  w->name = ToUtf8(env, name);
  w->capacity = size > 0 ? static_cast<size_t>(size) : 2048 * 1024;
  return reinterpret_cast<jlong>(w);
}

jlong Window_createFromParcel(JNIEnv* env, jclass, jobject) {
  Throw(env, "java/lang/UnsupportedOperationException", "CursorWindow does not cross processes here");
  return 0;
}

void Window_writeToParcel(JNIEnv* env, jclass, jlong, jobject) {
  Throw(env, "java/lang/UnsupportedOperationException", "CursorWindow does not cross processes here");
}

void Window_dispose(JNIEnv*, jclass, jlong p) { delete Win(p); }

jstring Window_name(JNIEnv* env, jclass, jlong p) { return env->NewStringUTF(Win(p)->name.c_str()); }

void Window_clear(JNIEnv*, jclass, jlong p) {
  Window* w = Win(p);
  w->rows.clear();
  w->used = 0;
  w->numColumns = 0;
}

jint Window_numRows(JNIEnv*, jclass, jlong p) { return static_cast<jint>(Win(p)->rows.size()); }

jboolean Window_setNumColumns(JNIEnv*, jclass, jlong p, jint n) {
  Window* w = Win(p);
  if (!w->rows.empty() && w->numColumns != n) return JNI_FALSE;  // as AOSP: fixed once rows exist
  w->numColumns = n;
  return JNI_TRUE;
}

jboolean Window_allocRow(JNIEnv*, jclass, jlong p) {
  Window* w = Win(p);
  size_t cost = static_cast<size_t>(w->numColumns) * kFieldOverhead;
  if (w->used + cost > w->capacity) return JNI_FALSE;
  w->rows.emplace_back(static_cast<size_t>(w->numColumns));
  w->used += cost;
  return JNI_TRUE;
}

void Window_freeLastRow(JNIEnv*, jclass, jlong p) {
  Window* w = Win(p);
  if (w->rows.empty()) return;
  size_t bytes = static_cast<size_t>(w->numColumns) * kFieldOverhead;
  for (const Field& f : w->rows.back()) bytes += FieldBytes(f);
  w->used -= std::min(bytes, w->used);
  w->rows.pop_back();
}

jint Window_type(JNIEnv* env, jclass, jlong p, jint row, jint column) {
  Field* f = FieldAt(env, Win(p), row, column);
  return f != nullptr ? f->type : kFieldNull;
}

jbyteArray Window_blob(JNIEnv* env, jclass, jlong p, jint row, jint column) {
  Field* f = FieldAt(env, Win(p), row, column);
  if (f == nullptr || f->type == kFieldNull) return nullptr;
  if (f->type == kFieldInteger || f->type == kFieldFloat) {
    ThrowSqlite(env, SQLITE_ERROR, nullptr, f->type == kFieldInteger ? "INTEGER data in nativeGetBlob "
                                                                       : "FLOAT data in nativeGetBlob ");
    return nullptr;
  }
  std::string bytes = f->blob;
  if (f->type == kFieldString) {  // a string's UTF-8 bytes, as AOSP keeps strings in the window
    CFStringRef s = CFStringCreateWithCharacters(nullptr, reinterpret_cast<const UniChar*>(f->text.data()),
                                                 static_cast<CFIndex>(f->text.size()));
    CFIndex length = 0;
    CFStringGetBytes(s, CFRangeMake(0, CFStringGetLength(s)), kCFStringEncodingUTF8, 0, false, nullptr, 0, &length);
    bytes.resize(static_cast<size_t>(length));
    CFStringGetBytes(s, CFRangeMake(0, CFStringGetLength(s)), kCFStringEncodingUTF8, 0, false,
                     reinterpret_cast<UInt8*>(&bytes[0]), length, nullptr);
    CFRelease(s);
  }
  jbyteArray out = env->NewByteArray(static_cast<jsize>(bytes.size()));
  env->SetByteArrayRegion(out, 0, static_cast<jsize>(bytes.size()), reinterpret_cast<const jbyte*>(bytes.data()));
  return out;
}

std::string FormatNumber(const Field& f) {
  char buf[64];
  if (f.type == kFieldInteger) {
    snprintf(buf, sizeof(buf), "%lld", static_cast<long long>(f.l));
  } else {
    snprintf(buf, sizeof(buf), "%g", f.d);  // as AOSP
  }
  return buf;
}

std::string Utf8Of(const std::u16string& text) {
  std::string out;
  for (size_t i = 0; i < text.size(); i++) {
    uint32_t c = text[i];
    if (c >= 0xD800 && c <= 0xDBFF && i + 1 < text.size() && text[i + 1] >= 0xDC00 && text[i + 1] <= 0xDFFF) {
      c = 0x10000 + ((c - 0xD800) << 10) + (text[++i] - 0xDC00);
    }
    if (c < 0x80) {
      out += static_cast<char>(c);
    } else if (c < 0x800) {
      out += static_cast<char>(0xC0 | (c >> 6));
      out += static_cast<char>(0x80 | (c & 0x3F));
    } else if (c < 0x10000) {
      out += static_cast<char>(0xE0 | (c >> 12));
      out += static_cast<char>(0x80 | ((c >> 6) & 0x3F));
      out += static_cast<char>(0x80 | (c & 0x3F));
    } else {
      out += static_cast<char>(0xF0 | (c >> 18));
      out += static_cast<char>(0x80 | ((c >> 12) & 0x3F));
      out += static_cast<char>(0x80 | ((c >> 6) & 0x3F));
      out += static_cast<char>(0x80 | (c & 0x3F));
    }
  }
  return out;
}

jstring Window_string(JNIEnv* env, jclass, jlong p, jint row, jint column) {
  Field* f = FieldAt(env, Win(p), row, column);
  if (f == nullptr || f->type == kFieldNull) return nullptr;
  switch (f->type) {
    case kFieldString:
      return env->NewString(reinterpret_cast<const jchar*>(f->text.data()), static_cast<jsize>(f->text.size()));
    case kFieldInteger:
    case kFieldFloat:
      return env->NewStringUTF(FormatNumber(*f).c_str());
    default:
      ThrowSqlite(env, SQLITE_ERROR, nullptr, "Unable to convert BLOB to string");
      return nullptr;
  }
}

void Window_copyStringToBuffer(JNIEnv* env, jclass, jlong p, jint row, jint column, jobject buffer) {
  Field* f = FieldAt(env, Win(p), row, column);
  if (f == nullptr) return;
  jclass cls = env->GetObjectClass(buffer);
  jfieldID dataField = env->GetFieldID(cls, "data", "[C");
  jfieldID sizeField = env->GetFieldID(cls, "sizeCopied", "I");
  std::u16string text;
  switch (f->type) {
    case kFieldNull: break;
    case kFieldString: text = f->text; break;
    case kFieldInteger:
    case kFieldFloat: {
      std::string s = FormatNumber(*f);
      text.assign(s.begin(), s.end());
      break;
    }
    default:
      ThrowSqlite(env, SQLITE_ERROR, nullptr, "Unable to convert BLOB to string");
      return;
  }
  jcharArray data = static_cast<jcharArray>(env->GetObjectField(buffer, dataField));
  if (data == nullptr || static_cast<size_t>(env->GetArrayLength(data)) < text.size()) {
    if (data != nullptr) env->DeleteLocalRef(data);
    data = env->NewCharArray(static_cast<jsize>(text.size()));
    env->SetObjectField(buffer, dataField, data);
  }
  env->SetCharArrayRegion(data, 0, static_cast<jsize>(text.size()), reinterpret_cast<const jchar*>(text.data()));
  env->SetIntField(buffer, sizeField, static_cast<jint>(text.size()));
  env->DeleteLocalRef(data);
}

jlong Window_long(JNIEnv* env, jclass, jlong p, jint row, jint column) {
  Field* f = FieldAt(env, Win(p), row, column);
  if (f == nullptr) return 0;
  switch (f->type) {
    case kFieldInteger: return f->l;
    case kFieldFloat: return static_cast<jlong>(f->d);
    case kFieldString: return strtoll(Utf8Of(f->text).c_str(), nullptr, 0);
    case kFieldNull: return 0;
    default: ThrowSqlite(env, SQLITE_ERROR, nullptr, "Unable to convert BLOB to long"); return 0;
  }
}

jdouble Window_double(JNIEnv* env, jclass, jlong p, jint row, jint column) {
  Field* f = FieldAt(env, Win(p), row, column);
  if (f == nullptr) return 0;
  switch (f->type) {
    case kFieldInteger: return static_cast<jdouble>(f->l);
    case kFieldFloat: return f->d;
    case kFieldString: return strtod(Utf8Of(f->text).c_str(), nullptr);
    case kFieldNull: return 0;
    default: ThrowSqlite(env, SQLITE_ERROR, nullptr, "Unable to convert BLOB to double"); return 0;
  }
}

jboolean Window_putBlob(JNIEnv* env, jclass, jlong p, jbyteArray value, jint row, jint column) {
  Field* f = FieldAt(env, Win(p), row, column);
  if (f == nullptr) return JNI_FALSE;
  Field v;
  v.type = kFieldBlob;
  jsize n = env->GetArrayLength(value);
  v.blob.resize(static_cast<size_t>(n));
  env->GetByteArrayRegion(value, 0, n, reinterpret_cast<jbyte*>(&v.blob[0]));
  return Store(Win(p), f, std::move(v));
}

jboolean Window_putString(JNIEnv* env, jclass, jlong p, jstring value, jint row, jint column) {
  Field* f = FieldAt(env, Win(p), row, column);
  if (f == nullptr) return JNI_FALSE;
  Field v;
  v.type = kFieldString;
  v.text = ToU16(env, value);
  return Store(Win(p), f, std::move(v));
}

jboolean Window_putLong(JNIEnv* env, jclass, jlong p, jlong value, jint row, jint column) {
  Field* f = FieldAt(env, Win(p), row, column);
  if (f == nullptr) return JNI_FALSE;
  Field v;
  v.type = kFieldInteger;
  v.l = value;
  return Store(Win(p), f, std::move(v));
}

jboolean Window_putDouble(JNIEnv* env, jclass, jlong p, jdouble value, jint row, jint column) {
  Field* f = FieldAt(env, Win(p), row, column);
  if (f == nullptr) return JNI_FALSE;
  Field v;
  v.type = kFieldFloat;
  v.d = value;
  return Store(Win(p), f, std::move(v));
}

jboolean Window_putNull(JNIEnv* env, jclass, jlong p, jint row, jint column) {
  Field* f = FieldAt(env, Win(p), row, column);
  if (f == nullptr) return JNI_FALSE;
  return Store(Win(p), f, Field());
}

enum CopyRowResult { kCopyOk, kCopyFull, kCopyError };

// One result row into the window's last row slot; a row that does not fit is taken back out.
CopyRowResult CopyRow(JNIEnv* env, Window* w, sqlite3_stmt* statement, int numColumns, int startPos, int addedRows) {
  if (!Window_allocRow(env, nullptr, reinterpret_cast<jlong>(w))) return kCopyFull;
  Field* row = w->rows.back().data();
  for (int i = 0; i < numColumns; i++) {
    Field v;
    switch (sqlite3_column_type(statement, i)) {
      case SQLITE_TEXT: {
        const void* text = sqlite3_column_text16(statement, i);
        v.type = kFieldString;
        v.text.assign(static_cast<const char16_t*>(text), static_cast<size_t>(sqlite3_column_bytes16(statement, i) / 2));
        break;
      }
      case SQLITE_INTEGER:
        v.type = kFieldInteger;
        v.l = sqlite3_column_int64(statement, i);
        break;
      case SQLITE_FLOAT:
        v.type = kFieldFloat;
        v.d = sqlite3_column_double(statement, i);
        break;
      case SQLITE_BLOB: {
        const void* blob = sqlite3_column_blob(statement, i);
        v.type = kFieldBlob;
        v.blob.assign(static_cast<const char*>(blob), static_cast<size_t>(sqlite3_column_bytes(statement, i)));
        break;
      }
      default:
        break;  // NULL
    }
    if (!Store(w, &row[i], std::move(v))) {
      Window_freeLastRow(env, nullptr, reinterpret_cast<jlong>(w));
      return kCopyFull;
    }
  }
  return kCopyOk;
}

// AOSP's nativeExecuteForCursorWindow: fills the window from startPos; if it fills before
// requiredPos, starts again from the row that did not fit. Returns startPos << 32 | rows seen
// (all rows when countAllRows).
jlong Connection_executeForCursorWindow(JNIEnv* env, jclass, jlong p, jlong s, jlong windowPtr, jint startPos,
                                        jint requiredPos, jboolean countAllRows) {
  Connection* connection = Conn(p);
  sqlite3_stmt* statement = Stmt(s);
  Window* w = Win(windowPtr);
  Window_clear(env, nullptr, windowPtr);
  int numColumns = sqlite3_column_count(statement);
  if (!Window_setNumColumns(env, nullptr, windowPtr, numColumns)) {
    ThrowSqlite(env, SQLITE_ERROR, nullptr, "Failed to set the number of columns");
    return 0;
  }
  int retryCount = 0, totalRows = 0, addedRows = 0;
  bool windowFull = false, gotException = false;
  while (!gotException && (!windowFull || countAllRows)) {
    int err = sqlite3_step(statement);
    if (err == SQLITE_ROW) {
      retryCount = 0;
      totalRows += 1;
      if (startPos >= totalRows || windowFull) continue;  // before the window, or past a full one
      CopyRowResult cpr = CopyRow(env, w, statement, numColumns, startPos, addedRows);
      if (cpr == kCopyFull && addedRows && startPos + addedRows <= requiredPos) {
        // Full before the row the caller needs: start the window again from here.
        Window_clear(env, nullptr, windowPtr);
        Window_setNumColumns(env, nullptr, windowPtr, numColumns);
        startPos += addedRows;
        addedRows = 0;
        cpr = CopyRow(env, w, statement, numColumns, startPos, addedRows);
      }
      if (cpr == kCopyOk) {
        addedRows += 1;
      } else if (cpr == kCopyFull) {
        windowFull = true;
      } else {
        gotException = true;
      }
    } else if (err == SQLITE_DONE) {
      break;
    } else if (err == SQLITE_LOCKED || err == SQLITE_BUSY) {
      if (retryCount > 50) {
        ThrowDb(env, connection->db, "retrycount exceeded");
        gotException = true;
      } else {
        usleep(1000);
        retryCount++;
      }
    } else {
      ThrowDb(env, connection->db);
      gotException = true;
    }
  }
  sqlite3_reset(statement);
  if (gotException || env->ExceptionCheck()) return 0;
  return (static_cast<jlong>(startPos) << 32) | static_cast<jlong>(static_cast<uint32_t>(totalRows));
}

jint Connection_dbLookaside(JNIEnv*, jclass, jlong p) {
  int cur = -1, high = -1;
  sqlite3_db_status(Conn(p)->db, SQLITE_DBSTATUS_LOOKASIDE_USED, &cur, &high, 0);
  return cur;
}

void Connection_cancel(JNIEnv*, jclass, jlong p) { Conn(p)->canceled = true; }

void Connection_resetCancel(JNIEnv*, jclass, jlong p, jboolean cancelable) {
  Connection* connection = Conn(p);
  connection->canceled = false;
  if (cancelable) {
    sqlite3_progress_handler(connection->db, 4, ProgressHandler, connection);
  } else {
    sqlite3_progress_handler(connection->db, 0, nullptr, nullptr);
  }
}

jint Connection_lastInsertRowId(JNIEnv*, jclass, jlong p) { return static_cast<jint>(sqlite3_last_insert_rowid(Conn(p)->db)); }
jlong Connection_changes(JNIEnv*, jclass, jlong p) { return sqlite3_changes64(Conn(p)->db); }
jlong Connection_totalChanges(JNIEnv*, jclass, jlong p) { return sqlite3_total_changes64(Conn(p)->db); }

// ---------------------------------------------------------------- raw statement (API 35)

void CheckRaw(JNIEnv* env, jlong s, int err) {
  if (err != SQLITE_OK) ThrowDb(env, sqlite3_db_handle(Stmt(s)));
}

jint Raw_bindParameterCount(JNIEnv*, jclass, jlong s) { return sqlite3_bind_parameter_count(Stmt(s)); }

jint Raw_bindParameterIndex(JNIEnv* env, jclass, jlong s, jstring name) {
  return sqlite3_bind_parameter_index(Stmt(s), ToUtf8(env, name).c_str());
}

jstring Raw_bindParameterName(JNIEnv* env, jclass, jlong s, jint i) {
  const char* name = sqlite3_bind_parameter_name(Stmt(s), i);
  return name == nullptr ? nullptr : env->NewStringUTF(name);
}

jint Raw_columnCount(JNIEnv*, jclass, jlong s) { return sqlite3_column_count(Stmt(s)); }

jint Raw_step(JNIEnv* env, jclass, jlong s, jboolean throwOnError) {
  int err = sqlite3_step(Stmt(s));
  if (throwOnError && err != SQLITE_ROW && err != SQLITE_DONE) ThrowDb(env, sqlite3_db_handle(Stmt(s)));
  return err;
}

void Raw_reset(JNIEnv* env, jclass, jlong s, jboolean clear) {
  int err = sqlite3_reset(Stmt(s));
  if (err == SQLITE_OK && clear) err = sqlite3_clear_bindings(Stmt(s));
  CheckRaw(env, s, err);
}

void Raw_clearBindings(JNIEnv* env, jclass, jlong s) { CheckRaw(env, s, sqlite3_clear_bindings(Stmt(s))); }

void Raw_bindBlob(JNIEnv* env, jclass, jlong s, jint i, jbyteArray value, jint offset, jint length) {
  std::vector<jbyte> bytes(static_cast<size_t>(length));
  env->GetByteArrayRegion(value, offset, length, bytes.data());
  if (env->ExceptionCheck()) return;
  CheckRaw(env, s, sqlite3_bind_blob(Stmt(s), i, bytes.data(), length, SQLITE_TRANSIENT));
}

void Raw_bindDouble(JNIEnv* env, jclass, jlong s, jint i, jdouble v) { CheckRaw(env, s, sqlite3_bind_double(Stmt(s), i, v)); }
void Raw_bindInt(JNIEnv* env, jclass, jlong s, jint i, jint v) { CheckRaw(env, s, sqlite3_bind_int(Stmt(s), i, v)); }
void Raw_bindLong(JNIEnv* env, jclass, jlong s, jint i, jlong v) { CheckRaw(env, s, sqlite3_bind_int64(Stmt(s), i, v)); }
void Raw_bindNull(JNIEnv* env, jclass, jlong s, jint i) { CheckRaw(env, s, sqlite3_bind_null(Stmt(s), i)); }

void Raw_bindText(JNIEnv* env, jclass, jlong s, jint i, jstring v) {
  const jchar* chars = env->GetStringChars(v, nullptr);
  int err = sqlite3_bind_text16(Stmt(s), i, chars, env->GetStringLength(v) * 2, SQLITE_TRANSIENT);
  env->ReleaseStringChars(v, chars);
  CheckRaw(env, s, err);
}

jint Raw_columnType(JNIEnv*, jclass, jlong s, jint c) { return sqlite3_column_type(Stmt(s), c); }

jstring Raw_columnName(JNIEnv* env, jclass, jlong s, jint c) {
  const char* name = sqlite3_column_name(Stmt(s), c);
  return name == nullptr ? nullptr : env->NewStringUTF(name);
}

jint Raw_columnBytes(JNIEnv*, jclass, jlong s, jint c) { return sqlite3_column_bytes(Stmt(s), c); }

jbyteArray Raw_columnBlob(JNIEnv* env, jclass, jlong s, jint c) {
  const void* blob = sqlite3_column_blob(Stmt(s), c);
  int n = sqlite3_column_bytes(Stmt(s), c);
  if (blob == nullptr && sqlite3_column_type(Stmt(s), c) == SQLITE_NULL) return nullptr;
  jbyteArray out = env->NewByteArray(n);
  if (n > 0) env->SetByteArrayRegion(out, 0, n, static_cast<const jbyte*>(blob));
  return out;
}

jint Raw_columnBuffer(JNIEnv* env, jclass, jlong s, jint c, jbyteArray value, jint offset, jint length, jint srcOffset) {
  const void* blob = sqlite3_column_blob(Stmt(s), c);
  int n = sqlite3_column_bytes(Stmt(s), c);
  if (blob == nullptr || srcOffset >= n) return 0;
  int count = std::min(length, n - srcOffset);
  env->SetByteArrayRegion(value, offset, count, static_cast<const jbyte*>(blob) + srcOffset);
  return count;
}

jdouble Raw_columnDouble(JNIEnv*, jclass, jlong s, jint c) { return sqlite3_column_double(Stmt(s), c); }
jint Raw_columnInt(JNIEnv*, jclass, jlong s, jint c) { return sqlite3_column_int(Stmt(s), c); }
jlong Raw_columnLong(JNIEnv*, jclass, jlong s, jint c) { return sqlite3_column_int64(Stmt(s), c); }

jstring Raw_columnText(JNIEnv* env, jclass, jlong s, jint c) {
  const void* text = sqlite3_column_text16(Stmt(s), c);
  if (text == nullptr) return env->NewString(nullptr, 0);
  return NewString16(env, text, sqlite3_column_bytes16(Stmt(s), c));
}

// ---------------------------------------------------------------- global and debug

jint Global_releaseMemory(JNIEnv*, jclass) { return sqlite3_release_memory(8 * 1024 * 1024); }

void Debug_pagerStats(JNIEnv* env, jclass, jobject stats) {
  int memoryUsed = 0, pageCacheOverflow = 0, largestMemAlloc = 0, unused = 0;
  sqlite3_status(SQLITE_STATUS_MEMORY_USED, &memoryUsed, &unused, 0);
  sqlite3_status(SQLITE_STATUS_MALLOC_SIZE, &unused, &largestMemAlloc, 0);
  sqlite3_status(SQLITE_STATUS_PAGECACHE_OVERFLOW, &pageCacheOverflow, &unused, 0);
  jclass cls = env->GetObjectClass(stats);
  env->SetIntField(stats, env->GetFieldID(cls, "memoryUsed", "I"), memoryUsed);
  env->SetIntField(stats, env->GetFieldID(cls, "pageCacheOverflow", "I"), pageCacheOverflow);
  env->SetIntField(stats, env->GetFieldID(cls, "largestMemAlloc", "I"), largestMemAlloc);
}

}  // namespace

#define NM(name, sig, fn) {const_cast<char*>(name), const_cast<char*>(sig), reinterpret_cast<void*>(fn)}

namespace {

bool RegisterClass(JNIEnv* env, const char* cls, const JNINativeMethod* methods, int n, DzCheckJavaFn checkJava) {
  jclass c = env->FindClass(cls);
  if (c == nullptr || env->RegisterNatives(c, methods, n) != JNI_OK) {
    checkJava(env, cls);  // a missing class or method is a framework bug: stop with the reason
    return false;
  }
  env->DeleteLocalRef(c);
  return true;
}

}  // namespace

void DzRegisterSqliteNatives(JNIEnv* env, DzCheckJavaFn checkJava) {
  env->GetJavaVM(&gSqliteVm);
  static const JNINativeMethod connection[] = {
      NM("nativeOpen", "(Ljava/lang/String;ILjava/lang/String;ZZII)J", Connection_open),
      NM("nativeClose", "(JZ)V", Connection_close),
      NM("nativeRegisterCustomScalarFunction", "(JLjava/lang/String;Ljava/util/function/UnaryOperator;)V",
         Connection_registerScalar),
      NM("nativeRegisterCustomAggregateFunction", "(JLjava/lang/String;Ljava/util/function/BinaryOperator;)V",
         Connection_registerAggregate),
      NM("nativeRegisterLocalizedCollators", "(JLjava/lang/String;)V", Connection_registerLocalizedCollators),
      NM("nativePrepareStatement", "(JLjava/lang/String;)J", Connection_prepare),
      NM("nativeFinalizeStatement", "(JJ)V", Connection_finalize),
      NM("nativeGetParameterCount", "(JJ)I", Connection_parameterCount),
      NM("nativeIsReadOnly", "(JJ)Z", Connection_isReadOnly),
      NM("nativeUpdatesTempOnly", "(JJ)Z", Connection_updatesTempOnly),
      NM("nativeGetColumnCount", "(JJ)I", Connection_columnCount),
      NM("nativeGetColumnName", "(JJI)Ljava/lang/String;", Connection_columnName),
      NM("nativeBindNull", "(JJI)V", Connection_bindNull),
      NM("nativeBindLong", "(JJIJ)V", Connection_bindLong),
      NM("nativeBindDouble", "(JJID)V", Connection_bindDouble),
      NM("nativeBindString", "(JJILjava/lang/String;)V", Connection_bindString),
      NM("nativeBindBlob", "(JJI[B)V", Connection_bindBlob),
      NM("nativeResetStatementAndClearBindings", "(JJ)V", Connection_resetAndClear),
      NM("nativeExecute", "(JJZ)V", Connection_execute),
      NM("nativeExecuteForLong", "(JJ)J", Connection_executeForLong),
      NM("nativeExecuteForString", "(JJ)Ljava/lang/String;", Connection_executeForString),
      NM("nativeExecuteForBlobFileDescriptor", "(JJ)I", Connection_executeForBlobFileDescriptor),
      NM("nativeExecuteForChangedRowCount", "(JJ)I", Connection_executeForChangedRowCount),
      NM("nativeExecuteForLastInsertedRowId", "(JJ)J", Connection_executeForLastInsertedRowId),
      NM("nativeExecuteForCursorWindow", "(JJJIIZ)J", Connection_executeForCursorWindow),
      NM("nativeGetDbLookaside", "(J)I", Connection_dbLookaside),
      NM("nativeCancel", "(J)V", Connection_cancel),
      NM("nativeResetCancel", "(JZ)V", Connection_resetCancel),
      NM("nativeLastInsertRowId", "(J)I", Connection_lastInsertRowId),
      NM("nativeChanges", "(J)J", Connection_changes),
      NM("nativeTotalChanges", "(J)J", Connection_totalChanges),
  };
  static const JNINativeMethod window[] = {
      NM("nativeCreate", "(Ljava/lang/String;I)J", Window_create),
      NM("nativeCreateFromParcel", "(Landroid/os/Parcel;)J", Window_createFromParcel),
      NM("nativeDispose", "(J)V", Window_dispose),
      NM("nativeWriteToParcel", "(JLandroid/os/Parcel;)V", Window_writeToParcel),
      NM("nativeGetName", "(J)Ljava/lang/String;", Window_name),
      NM("nativeGetBlob", "(JII)[B", Window_blob),
      NM("nativeGetString", "(JII)Ljava/lang/String;", Window_string),
      NM("nativeCopyStringToBuffer", "(JIILandroid/database/CharArrayBuffer;)V", Window_copyStringToBuffer),
      NM("nativePutBlob", "(J[BII)Z", Window_putBlob),
      NM("nativePutString", "(JLjava/lang/String;II)Z", Window_putString),
      NM("nativeClear", "(J)V", Window_clear),
      NM("nativeGetNumRows", "(J)I", Window_numRows),
      NM("nativeSetNumColumns", "(JI)Z", Window_setNumColumns),
      NM("nativeAllocRow", "(J)Z", Window_allocRow),
      NM("nativeFreeLastRow", "(J)V", Window_freeLastRow),
      NM("nativeGetType", "(JII)I", Window_type),
      NM("nativeGetLong", "(JII)J", Window_long),
      NM("nativeGetDouble", "(JII)D", Window_double),
      NM("nativePutLong", "(JJII)Z", Window_putLong),
      NM("nativePutDouble", "(JDII)Z", Window_putDouble),
      NM("nativePutNull", "(JII)Z", Window_putNull),
  };
  static const JNINativeMethod raw[] = {
      NM("nativeBindParameterCount", "(J)I", Raw_bindParameterCount),
      NM("nativeBindParameterIndex", "(JLjava/lang/String;)I", Raw_bindParameterIndex),
      NM("nativeBindParameterName", "(JI)Ljava/lang/String;", Raw_bindParameterName),
      NM("nativeColumnCount", "(J)I", Raw_columnCount),
      NM("nativeStep", "(JZ)I", Raw_step),
      NM("nativeReset", "(JZ)V", Raw_reset),
      NM("nativeClearBindings", "(J)V", Raw_clearBindings),
      NM("nativeBindBlob", "(JI[BII)V", Raw_bindBlob),
      NM("nativeBindDouble", "(JID)V", Raw_bindDouble),
      NM("nativeBindInt", "(JII)V", Raw_bindInt),
      NM("nativeBindLong", "(JIJ)V", Raw_bindLong),
      NM("nativeBindNull", "(JI)V", Raw_bindNull),
      NM("nativeBindText", "(JILjava/lang/String;)V", Raw_bindText),
      NM("nativeColumnType", "(JI)I", Raw_columnType),
      NM("nativeColumnName", "(JI)Ljava/lang/String;", Raw_columnName),
      NM("nativeColumnBytes", "(JI)I", Raw_columnBytes),
      NM("nativeColumnBlob", "(JI)[B", Raw_columnBlob),
      NM("nativeColumnBuffer", "(JI[BIII)I", Raw_columnBuffer),
      NM("nativeColumnDouble", "(JI)D", Raw_columnDouble),
      NM("nativeColumnInt", "(JI)I", Raw_columnInt),
      NM("nativeColumnLong", "(JI)J", Raw_columnLong),
      NM("nativeColumnText", "(JI)Ljava/lang/String;", Raw_columnText),
  };
  static const JNINativeMethod global[] = {
      NM("nativeReleaseMemory", "()I", Global_releaseMemory),
  };
  static const JNINativeMethod debug[] = {
      NM("nativeGetPagerStats", "(Landroid/database/sqlite/SQLiteDebug$PagerStats;)V", Debug_pagerStats),
  };
#define REG(cls, table) RegisterClass(env, cls, table, static_cast<int>(sizeof(table) / sizeof(table[0])), checkJava)
  REG("android/database/sqlite/SQLiteConnection", connection);
  REG("android/database/CursorWindow", window);
  REG("android/database/sqlite/SQLiteRawStatement", raw);
  REG("android/database/sqlite/SQLiteGlobal", global);
  REG("android/database/sqlite/SQLiteDebug", debug);
#undef REG
}
