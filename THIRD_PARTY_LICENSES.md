# Drittanbieter-Lizenzen / Third-Party Licenses

**VideoPlayerApp 1.1.0** · Stand: 9. Dezember 2026

Diese App steht selbst unter der [MIT-Lizenz](LICENSE). Sie nutzt die folgenden Open-Source-Bibliotheken. Die jeweiligen Lizenzen gelten zusätzlich und bleiben unberührt.

> Die Versionsnummern entsprechen dem Stand von Version 1.1.0. Bei Aktualisierungen können sich Versionen ändern; die Lizenzfamilie bleibt in der Regel gleich. Maßgeblich sind die Lizenzdateien der jeweiligen Artefakte.

---

## 1. Übersicht nach Lizenz

| Lizenz | Komponenten |
|---|---|
| Apache License 2.0 | AndroidX (Core, Activity, Lifecycle, Compose, Media3, Room, WorkManager, Test), Kotlin, Kotlin Coroutines, Coil, Material Icons |
| Eclipse Public License 1.0 | JUnit 4 (nur Tests) |
| MIT | Robolectric (nur Tests), dieses Projekt selbst |
| JSON License | org.json (nur Tests) |
| BSD 3-Clause | R8 / D8 (Build-Tool, nicht in der APK enthalten) |
| Apache License 2.0 | Android Gradle Plugin, Gradle (Build-Tools, nicht in der APK enthalten) |

---

## 2. Laufzeitabhängigkeiten (in der APK enthalten)

### 2.1 AndroidX / Jetpack

- **androidx.core:core-ktx 1.13.1**
- **androidx.activity:activity-compose 1.9.3**
- **androidx.lifecycle:lifecycle-runtime-ktx 2.8.7**
- **androidx.lifecycle:lifecycle-runtime-compose 2.8.7**
- **androidx.lifecycle:lifecycle-viewmodel-compose 2.8.7**
- **androidx.compose:compose-bom 2024.12.01** (u. a. Compose UI, Graphics, Material3, Material Icons Extended)
- **androidx.media3:media3-exoplayer 1.4.1**
- **androidx.media3:media3-session 1.4.1**
- **androidx.media3:media3-ui 1.4.1**
- **androidx.room:room-runtime 2.6.1**
- **androidx.room:room-ktx 2.6.1**
- **androidx.work:work-runtime-ktx 2.10.1**

Copyright © The Android Open Source Project.
Lizenziert unter der **Apache License, Version 2.0**.
<https://www.apache.org/licenses/LICENSE-2.0>

Media3 enthält bzw. bündelt Komponenten von **ExoPlayer** (Copyright © The Android Open Source Project, Apache 2.0). ExoPlayer nutzt die auf dem Gerät vorhandenen Media-Codecs; es werden keine separaten proprietären Codecs mitgeliefert.

### 2.2 Kotlin und Coroutines

- **Kotlin Standard Library 2.0.21** (implizit über die Kotlin-Plugin-Version)
- **org.jetbrains.kotlinx:kotlinx-coroutines-android 1.8.1**

Copyright © JetBrains s.r.o. und Kotlin Contributors.
Lizenziert unter der **Apache License, Version 2.0**.
<https://github.com/JetBrains/kotlin/blob/master/license/LICENSE.txt>

### 2.3 Coil (Bild- und Thumbnail-Laden)

- **io.coil-kt:coil-compose 2.7.0**
- **io.coil-kt:coil-video 2.7.0**

Copyright © Coil Contributors.
Lizenziert unter der **Apache License, Version 2.0**.
<https://github.com/coil-kt/coil/blob/main/LICENSE.txt>

Coil-video verwendet `MediaMetadataRetriever` des Android-Systems zur lokalen Erzeugung von Vorschaubildern. Die Videos werden dabei nicht verändert.

### 2.4 Material Icons

Über `androidx.compose.material:material-icons-extended` eingebunden.
Copyright © Google LLC.
Lizenziert unter der **Apache License, Version 2.0**.

---

## 3. Nur für Tests verwendete Abhängigkeiten (nicht in der Release-APK)

- **junit:junit 4.13.2** — Eclipse Public License 1.0 (<https://www.eclipse.org/legal/epl-v10.html>)
- **org.robolectric:robolectric 4.14.1** — MIT License (<https://github.com/robolectric/robolectric/blob/master/LICENSE>)
- **androidx.test:core / core-ktx / runner / rules / ext:junit / espresso-core** — Apache License 2.0
- **androidx.room:room-testing 2.6.1** — Apache License 2.0
- **org.jetbrains.kotlinx:kotlinx-coroutines-test 1.9.0** — Apache License 2.0
- **org.json:json 20240303** — JSON License („The Software shall be used for Good, not Evil“), Copyright © JSON.org

Diese Bibliotheken werden nicht mit der veröffentlichten APK ausgeliefert.

---

## 4. Build-Tools (nicht in der APK enthalten)

- **Android Gradle Plugin 8.13.2** — Apache License 2.0
- **Gradle 8.14.3** — Apache License 2.0
- **R8 / D8** — BSD 3-Clause License, Copyright © Google LLC
- **KSP 2.0.21-1.0.28** — Apache License 2.0

---

## 5. Vollständige Lizenztexte

### Apache License 2.0 (Kurzverweis)

Der vollständige Text ist abrufbar unter:
<https://www.apache.org/licenses/LICENSE-2.0>

Auszug der Bedingungen:

- Weitergabe von Quell- oder Binärform ist erlaubt, sofern Lizenz- und Copyright-Hinweise beibehalten werden.
- Geänderte Dateien müssen als geändert gekennzeichnet werden.
- Der Lizenztext ist beizufügen; NOTICE-Dateien sind zu übernehmen, sofern vorhanden.
- Keine Nutzung von Marken der Lizenzgeber ohne Erlaubnis.
- Bereitstellung „AS IS“, ohne Gewährleistung.

### MIT License (Robolectric, dieses Projekt)

```text
Permission is hereby granted, free of charge, to any person obtaining a copy
of this software and associated documentation files (the "Software"), to deal
in the Software without restriction, including without limitation the rights
to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
copies of the Software, and to permit persons to whom the Software is
furnished to do so, subject to the following conditions:

The above copyright notice and this permission notice shall be included in all
copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
SOFTWARE.
```

### Eclipse Public License 1.0 (JUnit 4)

Vollständiger Text: <https://www.eclipse.org/legal/epl-v10.html>

### JSON License (org.json, nur Tests)

```text
Copyright (c) 2002 JSON.org

Permission is hereby granted, free of charge, to any person obtaining a copy
of this software and associated documentation files (the "Software"), to deal
in the Software without restriction, including without limitation the rights
to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
copies of the Software, and to permit persons to whom the Software is
furnished to do so, subject to the following conditions:

The above copyright notice and this permission notice shall be included in all
copies or substantial portions of the Software.

The Software shall be used for Good, not Evil.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
SOFTWARE.
```

### BSD 3-Clause (R8/D8, Build-Tool)

```text
Copyright (c) 2016, Google Inc. All rights reserved.

Redistribution and use in source and binary forms, with or without
modification, are permitted provided that the following conditions are met:

1. Redistributions of source code must retain the above copyright notice,
   this list of conditions and the following disclaimer.
2. Redistributions in binary form must reproduce the above copyright notice,
   this list of conditions and the following disclaimer in the documentation
   and/or other materials provided with the distribution.
3. Neither the name of Google Inc. nor the names of its contributors may be
   used to endorse or promote products derived from this software without
   specific prior written permission.

THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS "AS IS"
AND ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE
IMPLIED WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE
ARE DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT OWNER OR CONTRIBUTORS BE
LIABLE FOR ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, OR
CONSEQUENTIAL DAMAGES (INCLUDING, BUT NOT LIMITED TO, PROCUREMENT OF
SUBSTITUTE GOODS OR SERVICES; LOSS OF USE, DATA, OR PROFITS; OR BUSINESS
INTERRUPTION) HOWEVER CAUSED AND ON ANY THEORY OF LIABILITY, WHETHER IN
CONTRACT, STRICT LIABILITY, OR TORT (INCLUDING NEGLIGENCE OR OTHERWISE)
ARISING IN ANY WAY OUT OF THE USE OF THIS SOFTWARE, EVEN IF ADVISED OF THE
POSSIBILITY OF SUCH DAMAGE.
```

---

## 6. Hinweis zu Patenten und Marken

Die Apache-2.0-Lizenz enthält eine ausdrückliche Patentlizenz der Beitragenden. Markenrechte werden dadurch nicht übertragen. Die Nennung von „Android“, „Google“, „GitHub“ usw. dient nur der Beschreibung und begründet keine Partnerschaft oder Empfehlung.

---

## 7. Meldung von Lizenzproblemen

Falls eine Lizenzangabe fehlerhaft oder unvollständig ist, bitte über <https://github.com/Baschar2010/VideoPlayerApp/issues> melden. Berechtigte Hinweise werden geprüft und die Dokumentation korrigiert.
