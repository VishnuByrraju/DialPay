use std::ffi::{CStr, CString};
use std::os::raw::c_char;
use std::ptr;

use dialpay_core::UssdEngine;
use jni::objects::{JClass, JString};
use jni::sys::{jlong, jstring};
use jni::JNIEnv;

pub struct RustSession {
    engine: UssdEngine,
}

impl Default for RustSession {
    fn default() -> Self {
        Self {
            engine: UssdEngine::new(),
        }
    }
}

impl RustSession {
    pub fn new() -> Self {
        Self::default()
    }

    pub fn start(&mut self) -> String {
        self.engine.start()
    }

    pub fn submit(&mut self, input: &str) -> String {
        match self.engine.submit(input) {
            Ok(next) => next,
            Err(err) => format!("ERR:{err}"),
        }
    }
}

#[repr(C)]
pub struct SessionHandle {
    session: RustSession,
}

fn into_c_string_ptr(value: String) -> *mut c_char {
    match CString::new(value) {
        Ok(c) => c.into_raw(),
        Err(_) => ptr::null_mut(),
    }
}

#[no_mangle]
pub extern "C" fn dialpay_session_new() -> *mut SessionHandle {
    let handle = SessionHandle {
        session: RustSession::new(),
    };
    Box::into_raw(Box::new(handle))
}

#[no_mangle]
/// # Safety
///
/// `handle` must be a pointer returned by `dialpay_session_new` and must not
/// be used after this call.
pub unsafe extern "C" fn dialpay_session_free(handle: *mut SessionHandle) {
    if handle.is_null() {
        return;
    }
    let _ = unsafe { Box::from_raw(handle) };
}

#[no_mangle]
/// # Safety
///
/// `value` must be a pointer returned by this library and must not be used
/// after this call.
pub unsafe extern "C" fn dialpay_string_free(value: *mut c_char) {
    if value.is_null() {
        return;
    }
    let _ = unsafe { CString::from_raw(value) };
}

#[no_mangle]
/// # Safety
///
/// `handle` must be a valid pointer returned by `dialpay_session_new`.
pub unsafe extern "C" fn dialpay_session_start(handle: *mut SessionHandle) -> *mut c_char {
    if handle.is_null() {
        return ptr::null_mut();
    }

    let session = unsafe { &mut (*handle).session };
    into_c_string_ptr(session.start())
}

#[no_mangle]
/// # Safety
///
/// `handle` must be a valid pointer returned by `dialpay_session_new` and
/// `input` must be a valid NUL-terminated UTF-8 string pointer.
pub unsafe extern "C" fn dialpay_session_submit(
    handle: *mut SessionHandle,
    input: *const c_char,
) -> *mut c_char {
    if handle.is_null() || input.is_null() {
        return ptr::null_mut();
    }

    let session = unsafe { &mut (*handle).session };
    let c_input = match unsafe { CStr::from_ptr(input) }.to_str() {
        Ok(v) => v,
        Err(_) => return ptr::null_mut(),
    };

    let output = session.submit(c_input);
    into_c_string_ptr(output)
}

fn to_jstring(env: JNIEnv<'_>, value: String) -> jstring {
    match env.new_string(value) {
        Ok(v) => v.into_raw(),
        Err(_) => ptr::null_mut(),
    }
}

#[no_mangle]
pub extern "system" fn Java_com_dialpay_shell_NativeRustBridge_nativeCreateSession(
    _env: JNIEnv<'_>,
    _class: JClass<'_>,
) -> jlong {
    dialpay_session_new() as jlong
}

#[no_mangle]
/// # Safety
///
/// `handle` must be a value returned by `nativeCreateSession`.
pub unsafe extern "system" fn Java_com_dialpay_shell_NativeRustBridge_nativeFreeSession(
    _env: JNIEnv<'_>,
    _class: JClass<'_>,
    handle: jlong,
) {
    unsafe { dialpay_session_free(handle as *mut SessionHandle) };
}

#[no_mangle]
/// # Safety
///
/// `handle` must be a value returned by `nativeCreateSession` and still valid.
pub unsafe extern "system" fn Java_com_dialpay_shell_NativeRustBridge_nativeStartSession(
    env: JNIEnv<'_>,
    _class: JClass<'_>,
    handle: jlong,
) -> jstring {
    let output_ptr = unsafe { dialpay_session_start(handle as *mut SessionHandle) };
    if output_ptr.is_null() {
        return to_jstring(env, String::new());
    }

    let output = unsafe { CStr::from_ptr(output_ptr) }
        .to_string_lossy()
        .into_owned();
    unsafe { dialpay_string_free(output_ptr) };
    to_jstring(env, output)
}

#[no_mangle]
/// # Safety
///
/// `handle` must be a value returned by `nativeCreateSession` and still valid.
pub unsafe extern "system" fn Java_com_dialpay_shell_NativeRustBridge_nativeSubmitInput(
    mut env: JNIEnv<'_>,
    _class: JClass<'_>,
    handle: jlong,
    input: JString<'_>,
) -> jstring {
    let input_value = match env.get_string(&input) {
        Ok(v) => v.to_string_lossy().into_owned(),
        Err(_) => return to_jstring(env, String::new()),
    };

    let c_input = match CString::new(input_value) {
        Ok(v) => v,
        Err(_) => return to_jstring(env, String::new()),
    };

    let output_ptr =
        unsafe { dialpay_session_submit(handle as *mut SessionHandle, c_input.as_ptr()) };
    if output_ptr.is_null() {
        return to_jstring(env, String::new());
    }

    let output = unsafe { CStr::from_ptr(output_ptr) }
        .to_string_lossy()
        .into_owned();
    unsafe { dialpay_string_free(output_ptr) };
    to_jstring(env, output)
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn safe_wrapper_flow_works() {
        let mut session = RustSession::new();
        assert_eq!(session.start(), "*99#");
        assert_eq!(session.submit("1"), "1");
        assert_eq!(session.submit("3"), "3");
        assert_eq!(session.submit("alice@upi"), "alice@upi");
        assert_eq!(session.submit("10"), "10");
        assert_eq!(session.submit("1"), "1");
        assert_eq!(session.submit("1234"), "1234");
    }

    #[test]
    fn safe_wrapper_returns_error_prefix() {
        let mut session = RustSession::new();
        let output = session.submit("1");
        assert!(output.starts_with("ERR:"));
    }
}
