@echo off
setlocal
set "MANILA_JAVA=java.exe"
if defined JAVA_HOME (
    set "MANILA_JAVA=%JAVA_HOME%\bin\java.exe"
)
"%MANILA_JAVA%" -classpath "%~dp0gradle\wrapper\gradle-wrapper.jar" org.gradle.wrapper.GradleWrapperMain %*
exit /b %ERRORLEVEL%
