@echo off
chcp 65001 >nul
java -cp "%~dp0target\classes" ru.vsu.durak.cli.Main %*
