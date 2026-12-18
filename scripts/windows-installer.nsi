Unicode true
!include "MUI2.nsh"

!ifndef VERSION
  !error "VERSION must be defined (e.g. -DVERSION=14.2.0)"
!endif
!ifndef STAGE_DIR
  !error "STAGE_DIR must be defined"
!endif
!ifndef ICON_PATH
  !error "ICON_PATH must be defined"
!endif
!ifndef OUT_FILE
  !error "OUT_FILE must be defined"
!endif

Name "Metrolist+ ${VERSION}"
OutFile "${OUT_FILE}"
InstallDir "$LOCALAPPDATA\Programs\Metrolist+"
InstallDirRegKey HKCU "Software\Microsoft\Windows\CurrentVersion\Uninstall\MetrolistPlus" "InstallLocation"
RequestExecutionLevel user
BrandingText "Metrolist+ ${VERSION}"
SetCompressor /SOLID lzma

!define MUI_ICON "${ICON_PATH}"
!define MUI_UNICON "${ICON_PATH}"
!define MUI_ABORTWARNING
!define MUI_FINISHPAGE_RUN "$INSTDIR\Metrolist.exe"
!define MUI_FINISHPAGE_RUN_TEXT "Launch Metrolist+"

!insertmacro MUI_PAGE_WELCOME
!insertmacro MUI_PAGE_DIRECTORY
!insertmacro MUI_PAGE_INSTFILES
!insertmacro MUI_PAGE_FINISH

!insertmacro MUI_UNPAGE_CONFIRM
!insertmacro MUI_UNPAGE_INSTFILES

!insertmacro MUI_LANGUAGE "English"

Section "Metrolist+" SecMain
    SectionIn RO
    ; Close any running instance before replacing application files.
    nsExec::ExecToLog 'taskkill /IM "Metrolist.exe" /F'
    Sleep 400

    ; Clear previous app/runtime directories so stale JARs do not accumulate across updates.
    RMDir /r "$INSTDIR\app"
    RMDir /r "$INSTDIR\runtime"

    SetOutPath "$INSTDIR"
    File /r "${STAGE_DIR}\*.*"

    WriteUninstaller "$INSTDIR\Uninstall.exe"

    CreateDirectory "$SMPROGRAMS\Metrolist+"
    CreateShortcut "$SMPROGRAMS\Metrolist+\Metrolist+.lnk" "$INSTDIR\Metrolist.exe" "" "$INSTDIR\Metrolist.exe" 0
    CreateShortcut "$SMPROGRAMS\Metrolist+\Uninstall Metrolist+.lnk" "$INSTDIR\Uninstall.exe"

    WriteRegStr HKCU "Software\Microsoft\Windows\CurrentVersion\Uninstall\MetrolistPlus" "DisplayName" "Metrolist+"
    WriteRegStr HKCU "Software\Microsoft\Windows\CurrentVersion\Uninstall\MetrolistPlus" "DisplayVersion" "${VERSION}"
    WriteRegStr HKCU "Software\Microsoft\Windows\CurrentVersion\Uninstall\MetrolistPlus" "Publisher" "Uzuki-P"
    WriteRegStr HKCU "Software\Microsoft\Windows\CurrentVersion\Uninstall\MetrolistPlus" "InstallLocation" "$INSTDIR"
    WriteRegStr HKCU "Software\Microsoft\Windows\CurrentVersion\Uninstall\MetrolistPlus" "DisplayIcon" "$INSTDIR\Metrolist.exe,0"
    WriteRegStr HKCU "Software\Microsoft\Windows\CurrentVersion\Uninstall\MetrolistPlus" "UninstallString" '"$INSTDIR\Uninstall.exe"'
    WriteRegDWORD HKCU "Software\Microsoft\Windows\CurrentVersion\Uninstall\MetrolistPlus" "NoModify" 1
    WriteRegDWORD HKCU "Software\Microsoft\Windows\CurrentVersion\Uninstall\MetrolistPlus" "NoRepair" 1
SectionEnd

Section "Desktop Shortcut" SecDesktop
    CreateShortcut "$DESKTOP\Metrolist+.lnk" "$INSTDIR\Metrolist.exe" "" "$INSTDIR\Metrolist.exe" 0
SectionEnd

Section "Uninstall"
    nsExec::ExecToLog 'taskkill /IM "Metrolist.exe" /F'
    Sleep 400

    Delete "$DESKTOP\Metrolist+.lnk"
    RMDir /r "$SMPROGRAMS\Metrolist+"
    RMDir /r "$INSTDIR"
    DeleteRegKey HKCU "Software\Microsoft\Windows\CurrentVersion\Uninstall\MetrolistPlus"
SectionEnd
