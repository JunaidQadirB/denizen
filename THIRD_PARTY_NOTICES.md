# Third-party notices

Denizen runs Android apps on macOS. Its Java framework (`lanej/framework/src`) is mostly our
own code; where Android's framework is pure logic, files are copied from the Android Open Source
Project under the Apache License 2.0, as listed below. Each copied file keeps its original
license header; files changed for Denizen say so in a "Modified for Denizen" line in that
header.

No Google Play Services, GMS or other proprietary Google code is included.

## Files copied from the Android Open Source Project

Source: the Android SDK Platform 36 sources package (`sources;android-36`, `Pkg.Revision=1`,
API level 36), which carries AOSP's `frameworks/base/core/java` at that release.

| File in this repository | AOSP source path | Changed |
|---|---|---|
| `lanej/framework/src/com/android/internal/util/StringPool.java` | `frameworks/base/core/java/com/android/internal/util/StringPool.java` | no |
| `lanej/framework/src/android/content/ContentUris.java` | `frameworks/base/core/java/android/content/ContentUris.java` | no |
| `lanej/framework/src/android/content/IntentFilter.java` | `frameworks/base/core/java/android/content/IntentFilter.java` | yes |
| `lanej/framework/src/android/content/OperationApplicationException.java` | `frameworks/base/core/java/android/content/OperationApplicationException.java` | no |
| `lanej/framework/src/android/content/UriMatcher.java` | `frameworks/base/core/java/android/content/UriMatcher.java` | no |
| `lanej/framework/src/android/database/AbstractCursor.java` | `frameworks/base/core/java/android/database/AbstractCursor.java` | no |
| `lanej/framework/src/android/database/AbstractWindowedCursor.java` | `frameworks/base/core/java/android/database/AbstractWindowedCursor.java` | no |
| `lanej/framework/src/android/database/CharArrayBuffer.java` | `frameworks/base/core/java/android/database/CharArrayBuffer.java` | no |
| `lanej/framework/src/android/database/ContentObservable.java` | `frameworks/base/core/java/android/database/ContentObservable.java` | no |
| `lanej/framework/src/android/database/CrossProcessCursor.java` | `frameworks/base/core/java/android/database/CrossProcessCursor.java` | no |
| `lanej/framework/src/android/database/CrossProcessCursorWrapper.java` | `frameworks/base/core/java/android/database/CrossProcessCursorWrapper.java` | no |
| `lanej/framework/src/android/database/Cursor.java` | `frameworks/base/core/java/android/database/Cursor.java` | no |
| `lanej/framework/src/android/database/CursorIndexOutOfBoundsException.java` | `frameworks/base/core/java/android/database/CursorIndexOutOfBoundsException.java` | no |
| `lanej/framework/src/android/database/CursorWindow.java` | `frameworks/base/core/java/android/database/CursorWindow.java` | yes |
| `lanej/framework/src/android/database/CursorWindowAllocationException.java` | `frameworks/base/core/java/android/database/CursorWindowAllocationException.java` | no |
| `lanej/framework/src/android/database/CursorWrapper.java` | `frameworks/base/core/java/android/database/CursorWrapper.java` | no |
| `lanej/framework/src/android/database/DatabaseErrorHandler.java` | `frameworks/base/core/java/android/database/DatabaseErrorHandler.java` | no |
| `lanej/framework/src/android/database/DatabaseUtils.java` | `frameworks/base/core/java/android/database/DatabaseUtils.java` | no |
| `lanej/framework/src/android/database/DefaultDatabaseErrorHandler.java` | `frameworks/base/core/java/android/database/DefaultDatabaseErrorHandler.java` | no |
| `lanej/framework/src/android/database/MatrixCursor.java` | `frameworks/base/core/java/android/database/MatrixCursor.java` | no |
| `lanej/framework/src/android/database/MergeCursor.java` | `frameworks/base/core/java/android/database/MergeCursor.java` | no |
| `lanej/framework/src/android/database/SQLException.java` | `frameworks/base/core/java/android/database/SQLException.java` | no |
| `lanej/framework/src/android/database/sqlite/DatabaseObjectNotClosedException.java` | `frameworks/base/core/java/android/database/sqlite/DatabaseObjectNotClosedException.java` | no |
| `lanej/framework/src/android/database/sqlite/SQLiteAbortException.java` | `frameworks/base/core/java/android/database/sqlite/SQLiteAbortException.java` | no |
| `lanej/framework/src/android/database/sqlite/SQLiteAccessPermException.java` | `frameworks/base/core/java/android/database/sqlite/SQLiteAccessPermException.java` | no |
| `lanej/framework/src/android/database/sqlite/SQLiteBindOrColumnIndexOutOfRangeException.java` | `frameworks/base/core/java/android/database/sqlite/SQLiteBindOrColumnIndexOutOfRangeException.java` | no |
| `lanej/framework/src/android/database/sqlite/SQLiteBlobTooBigException.java` | `frameworks/base/core/java/android/database/sqlite/SQLiteBlobTooBigException.java` | no |
| `lanej/framework/src/android/database/sqlite/SQLiteCantOpenDatabaseException.java` | `frameworks/base/core/java/android/database/sqlite/SQLiteCantOpenDatabaseException.java` | no |
| `lanej/framework/src/android/database/sqlite/SQLiteClosable.java` | `frameworks/base/core/java/android/database/sqlite/SQLiteClosable.java` | no |
| `lanej/framework/src/android/database/sqlite/SQLiteCompatibilityWalFlags.java` | `frameworks/base/core/java/android/database/sqlite/SQLiteCompatibilityWalFlags.java` | no |
| `lanej/framework/src/android/database/sqlite/SQLiteConnection.java` | `frameworks/base/core/java/android/database/sqlite/SQLiteConnection.java` | yes |
| `lanej/framework/src/android/database/sqlite/SQLiteConnectionPool.java` | `frameworks/base/core/java/android/database/sqlite/SQLiteConnectionPool.java` | no |
| `lanej/framework/src/android/database/sqlite/SQLiteConstraintException.java` | `frameworks/base/core/java/android/database/sqlite/SQLiteConstraintException.java` | no |
| `lanej/framework/src/android/database/sqlite/SQLiteCursor.java` | `frameworks/base/core/java/android/database/sqlite/SQLiteCursor.java` | no |
| `lanej/framework/src/android/database/sqlite/SQLiteCursorDriver.java` | `frameworks/base/core/java/android/database/sqlite/SQLiteCursorDriver.java` | no |
| `lanej/framework/src/android/database/sqlite/SQLiteCustomFunction.java` | `frameworks/base/core/java/android/database/sqlite/SQLiteCustomFunction.java` | no |
| `lanej/framework/src/android/database/sqlite/SQLiteDatabase.java` | `frameworks/base/core/java/android/database/sqlite/SQLiteDatabase.java` | no |
| `lanej/framework/src/android/database/sqlite/SQLiteDatabaseConfiguration.java` | `frameworks/base/core/java/android/database/sqlite/SQLiteDatabaseConfiguration.java` | no |
| `lanej/framework/src/android/database/sqlite/SQLiteDatabaseCorruptException.java` | `frameworks/base/core/java/android/database/sqlite/SQLiteDatabaseCorruptException.java` | no |
| `lanej/framework/src/android/database/sqlite/SQLiteDatabaseLockedException.java` | `frameworks/base/core/java/android/database/sqlite/SQLiteDatabaseLockedException.java` | no |
| `lanej/framework/src/android/database/sqlite/SQLiteDatatypeMismatchException.java` | `frameworks/base/core/java/android/database/sqlite/SQLiteDatatypeMismatchException.java` | no |
| `lanej/framework/src/android/database/sqlite/SQLiteDebug.java` | `frameworks/base/core/java/android/database/sqlite/SQLiteDebug.java` | no |
| `lanej/framework/src/android/database/sqlite/SQLiteDirectCursorDriver.java` | `frameworks/base/core/java/android/database/sqlite/SQLiteDirectCursorDriver.java` | no |
| `lanej/framework/src/android/database/sqlite/SQLiteDiskIOException.java` | `frameworks/base/core/java/android/database/sqlite/SQLiteDiskIOException.java` | no |
| `lanej/framework/src/android/database/sqlite/SQLiteDoneException.java` | `frameworks/base/core/java/android/database/sqlite/SQLiteDoneException.java` | no |
| `lanej/framework/src/android/database/sqlite/SQLiteException.java` | `frameworks/base/core/java/android/database/sqlite/SQLiteException.java` | no |
| `lanej/framework/src/android/database/sqlite/SQLiteFullException.java` | `frameworks/base/core/java/android/database/sqlite/SQLiteFullException.java` | no |
| `lanej/framework/src/android/database/sqlite/SQLiteGlobal.java` | `frameworks/base/core/java/android/database/sqlite/SQLiteGlobal.java` | yes |
| `lanej/framework/src/android/database/sqlite/SQLiteMisuseException.java` | `frameworks/base/core/java/android/database/sqlite/SQLiteMisuseException.java` | no |
| `lanej/framework/src/android/database/sqlite/SQLiteOpenHelper.java` | `frameworks/base/core/java/android/database/sqlite/SQLiteOpenHelper.java` | no |
| `lanej/framework/src/android/database/sqlite/SQLiteOutOfMemoryException.java` | `frameworks/base/core/java/android/database/sqlite/SQLiteOutOfMemoryException.java` | no |
| `lanej/framework/src/android/database/sqlite/SQLiteProgram.java` | `frameworks/base/core/java/android/database/sqlite/SQLiteProgram.java` | no |
| `lanej/framework/src/android/database/sqlite/SQLiteQuery.java` | `frameworks/base/core/java/android/database/sqlite/SQLiteQuery.java` | no |
| `lanej/framework/src/android/database/sqlite/SQLiteQueryBuilder.java` | `frameworks/base/core/java/android/database/sqlite/SQLiteQueryBuilder.java` | no |
| `lanej/framework/src/android/database/sqlite/SQLiteRawStatement.java` | `frameworks/base/core/java/android/database/sqlite/SQLiteRawStatement.java` | no |
| `lanej/framework/src/android/database/sqlite/SQLiteReadOnlyDatabaseException.java` | `frameworks/base/core/java/android/database/sqlite/SQLiteReadOnlyDatabaseException.java` | no |
| `lanej/framework/src/android/database/sqlite/SQLiteSession.java` | `frameworks/base/core/java/android/database/sqlite/SQLiteSession.java` | no |
| `lanej/framework/src/android/database/sqlite/SQLiteStatement.java` | `frameworks/base/core/java/android/database/sqlite/SQLiteStatement.java` | no |
| `lanej/framework/src/android/database/sqlite/SQLiteStatementInfo.java` | `frameworks/base/core/java/android/database/sqlite/SQLiteStatementInfo.java` | no |
| `lanej/framework/src/android/database/sqlite/SQLiteTableLockedException.java` | `frameworks/base/core/java/android/database/sqlite/SQLiteTableLockedException.java` | no |
| `lanej/framework/src/android/database/sqlite/SQLiteTokenizer.java` | `frameworks/base/core/java/android/database/sqlite/SQLiteTokenizer.java` | no |
| `lanej/framework/src/android/database/sqlite/SQLiteTransactionListener.java` | `frameworks/base/core/java/android/database/sqlite/SQLiteTransactionListener.java` | no |
| `lanej/framework/src/android/database/StaleDataException.java` | `frameworks/base/core/java/android/database/StaleDataException.java` | no |
| `lanej/framework/src/android/graphics/ColorMatrix.java` | `frameworks/base/graphics/java/android/graphics/ColorMatrix.java` | no |
| `lanej/framework/src/android/opengl/Matrix.java` | `frameworks/base/opengl/java/android/opengl/Matrix.java` | yes |
| `lanej/framework/src/android/os/CountDownTimer.java` | `frameworks/base/core/java/android/os/CountDownTimer.java` | no |
| `lanej/framework/src/android/os/ParcelUuid.java` | `frameworks/base/core/java/android/os/ParcelUuid.java` | no |
| `lanej/framework/src/android/os/PatternMatcher.java` | `frameworks/base/core/java/android/os/PatternMatcher.java` | yes |
| `lanej/framework/src/android/preference/CheckBoxPreference.java` | `frameworks/base/core/java/android/preference/CheckBoxPreference.java` | yes |
| `lanej/framework/src/android/preference/DialogPreference.java` | `frameworks/base/core/java/android/preference/DialogPreference.java` | yes |
| `lanej/framework/src/android/preference/EditTextPreference.java` | `frameworks/base/core/java/android/preference/EditTextPreference.java` | yes |
| `lanej/framework/src/android/preference/GenericInflater.java` | `frameworks/base/core/java/android/preference/GenericInflater.java` | yes |
| `lanej/framework/src/android/preference/ListPreference.java` | `frameworks/base/core/java/android/preference/ListPreference.java` | yes |
| `lanej/framework/src/android/preference/MultiSelectListPreference.java` | `frameworks/base/core/java/android/preference/MultiSelectListPreference.java` | yes |
| `lanej/framework/src/android/preference/Preference.java` | `frameworks/base/core/java/android/preference/Preference.java` | yes |
| `lanej/framework/src/android/preference/PreferenceCategory.java` | `frameworks/base/core/java/android/preference/PreferenceCategory.java` | yes |
| `lanej/framework/src/android/preference/PreferenceDataStore.java` | `frameworks/base/core/java/android/preference/PreferenceDataStore.java` | no |
| `lanej/framework/src/android/preference/PreferenceFragment.java` | `frameworks/base/core/java/android/preference/PreferenceFragment.java` | yes |
| `lanej/framework/src/android/preference/PreferenceGroup.java` | `frameworks/base/core/java/android/preference/PreferenceGroup.java` | yes |
| `lanej/framework/src/android/preference/PreferenceGroupAdapter.java` | `frameworks/base/core/java/android/preference/PreferenceGroupAdapter.java` | no |
| `lanej/framework/src/android/preference/PreferenceInflater.java` | `frameworks/base/core/java/android/preference/PreferenceInflater.java` | yes |
| `lanej/framework/src/android/preference/PreferenceManager.java` | `frameworks/base/core/java/android/preference/PreferenceManager.java` | yes |
| `lanej/framework/src/android/preference/PreferenceScreen.java` | `frameworks/base/core/java/android/preference/PreferenceScreen.java` | yes |
| `lanej/framework/src/android/preference/SwitchPreference.java` | `frameworks/base/core/java/android/preference/SwitchPreference.java` | yes |
| `lanej/framework/src/android/preference/TwoStatePreference.java` | `frameworks/base/core/java/android/preference/TwoStatePreference.java` | yes |
| `lanej/framework/src/android/provider/BaseColumns.java` | `frameworks/base/core/java/android/provider/BaseColumns.java` | no |
| `lanej/framework/src/android/provider/ContactsContract.java` | `frameworks/base/core/java/android/provider/ContactsContract.java` | yes |
| `lanej/framework/src/android/provider/SyncStateContract.java` | `frameworks/base/core/java/android/provider/SyncStateContract.java` | yes |
| `lanej/framework/src/android/provider/Telephony.java` | `frameworks/base/core/java/android/provider/Telephony.java` | yes |
| `lanej/framework/src/android/text/format/DateFormat.java` | `frameworks/base/core/java/android/text/format/DateFormat.java` | yes |
| `lanej/framework/src/android/text/format/DateIntervalFormat.java` | `frameworks/base/core/java/android/text/format/DateIntervalFormat.java` | yes |
| `lanej/framework/src/android/text/format/DateTimeFormat.java` | `frameworks/base/core/java/android/text/format/DateTimeFormat.java` | no |
| `lanej/framework/src/android/text/format/DateUtils.java` | `frameworks/base/core/java/android/text/format/DateUtils.java` | yes |
| `lanej/framework/src/android/text/format/DateUtilsBridge.java` | `frameworks/base/core/java/android/text/format/DateUtilsBridge.java` | no |
| `lanej/framework/src/android/text/format/Formatter.java` | `frameworks/base/core/java/android/text/format/Formatter.java` | yes |
| `lanej/framework/src/android/text/format/RelativeDateTimeFormatter.java` | `frameworks/base/core/java/android/text/format/RelativeDateTimeFormatter.java` | no |
| `lanej/framework/src/android/text/format/Time.java` | `frameworks/base/core/java/android/text/format/Time.java` | yes |
| `lanej/framework/src/android/text/format/TimeFormatter.java` | `frameworks/base/core/java/android/text/format/TimeFormatter.java` | yes |
| `lanej/framework/src/android/text/util/Linkify.java` | `frameworks/base/core/java/android/text/util/Linkify.java` | yes |
| `lanej/framework/src/android/util/ArrayMap.java` | `frameworks/base/core/java/android/util/ArrayMap.java` | no |
| `lanej/framework/src/android/util/ArraySet.java` | `frameworks/base/core/java/android/util/ArraySet.java` | no |
| `lanej/framework/src/android/util/ContainerHelpers.java` | `frameworks/base/core/java/android/util/ContainerHelpers.java` | no |
| `lanej/framework/src/android/util/EmptyArray.java` | `frameworks/base/core/java/android/util/EmptyArray.java` | no |
| `lanej/framework/src/android/util/JsonReader.java` | `frameworks/base/core/java/android/util/JsonReader.java` | no |
| `lanej/framework/src/android/util/JsonScope.java` | `frameworks/base/core/java/android/util/JsonScope.java` | no |
| `lanej/framework/src/android/util/JsonToken.java` | `frameworks/base/core/java/android/util/JsonToken.java` | no |
| `lanej/framework/src/android/util/JsonWriter.java` | `frameworks/base/core/java/android/util/JsonWriter.java` | no |
| `lanej/framework/src/android/util/MalformedJsonException.java` | `frameworks/base/core/java/android/util/MalformedJsonException.java` | no |
| `lanej/framework/src/android/util/Patterns.java` | `frameworks/base/core/java/android/util/Patterns.java` | no |
| `lanej/framework/src/android/util/Rational.java` | `frameworks/base/core/java/android/util/Rational.java` | no |
| `lanej/framework/src/android/util/MapCollections.java` | `frameworks/base/core/java/android/util/MapCollections.java` | no |
| `lanej/framework/src/android/util/PrefixPrinter.java` | `frameworks/base/core/java/android/util/PrefixPrinter.java` | no |
| `lanej/framework/src/android/util/Printer.java` | `frameworks/base/core/java/android/util/Printer.java` | no |
| `lanej/framework/src/android/util/TimeFormatException.java` | `frameworks/base/core/java/android/util/TimeFormatException.java` | no |
| `lanej/framework/src/android/util/UtilConfig.java` | `frameworks/base/core/java/android/util/UtilConfig.java` | no |
| `lanej/framework/src/android/view/animation/Transformation.java` | `frameworks/base/core/java/android/view/animation/Transformation.java` | yes |
| `lanej/framework/src/android/view/ScaleGestureDetector.java` | `frameworks/base/core/java/android/view/ScaleGestureDetector.java` | no |
| `lanej/framework/src/android/widget/SectionIndexer.java` | `frameworks/base/core/java/android/widget/SectionIndexer.java` | no |

## Libraries built from the ART tree

`bouncycastle-hostdex.jar` (on the runtime's boot class path) is built from the stripped-down
BouncyCastle in the ART tree (`external/bouncycastle`), repackaged as `com.android.org.bouncycastle`
as AOSP does. Its license follows the AOSP notice below.

`okhttp-hostdex.jar` (also on the boot class path) is built from Android's okhttp and okio in the ART
tree (`external/okhttp`), repackaged as `com.android.okhttp` as AOSP does. They are licensed under the
Apache License 2.0, whose text is in the AOSP notice below.

`org.apache.http.legacy.jar` (not on the boot class path; added for apps that declare it or target
API 27 or lower) is built from Android's copy of Apache HttpClient, HttpCore, Commons Codec and
Commons Logging in the ART tree (`external/apache-http`). Copyright 2001-2006 The Apache Software
Foundation; licensed under the Apache License 2.0, whose text is in the AOSP notice below.

## OpenSSL

`lib/art/libdenizen-tls.dylib` (lane J's TLS, `lanej/launcher/denizen_tls.cc`) statically links
OpenSSL 3 (`libssl` and `libcrypto`, from Homebrew's `openssl@3`; the version is printed by
`lanej/build-j2.sh`). OpenSSL is Copyright (c) 1998-2025 The OpenSSL Project Authors and Copyright
(c) 1995-1998 Eric A. Young, Tim J. Hudson, and is licensed under the Apache License 2.0, whose text is
in the AOSP notice below (https://www.openssl.org/source/license.html). No OpenSSL source is modified.

## AOSP NOTICE and the Apache License 2.0

```

   Copyright (c) 2005-2008, The Android Open Source Project

   Licensed under the Apache License, Version 2.0 (the "License");
   you may not use this file except in compliance with the License.

   Unless required by applicable law or agreed to in writing, software
   distributed under the License is distributed on an "AS IS" BASIS,
   WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
   See the License for the specific language governing permissions and
   limitations under the License.


                                 Apache License
                           Version 2.0, January 2004
                        http://www.apache.org/licenses/

   TERMS AND CONDITIONS FOR USE, REPRODUCTION, AND DISTRIBUTION

   1. Definitions.

      "License" shall mean the terms and conditions for use, reproduction,
      and distribution as defined by Sections 1 through 9 of this document.

      "Licensor" shall mean the copyright owner or entity authorized by
      the copyright owner that is granting the License.

      "Legal Entity" shall mean the union of the acting entity and all
      other entities that control, are controlled by, or are under common
      control with that entity. For the purposes of this definition,
      "control" means (i) the power, direct or indirect, to cause the
      direction or management of such entity, whether by contract or
      otherwise, or (ii) ownership of fifty percent (50%) or more of the
      outstanding shares, or (iii) beneficial ownership of such entity.

      "You" (or "Your") shall mean an individual or Legal Entity
      exercising permissions granted by this License.

      "Source" form shall mean the preferred form for making modifications,
      including but not limited to software source code, documentation
      source, and configuration files.

      "Object" form shall mean any form resulting from mechanical
      transformation or translation of a Source form, including but
      not limited to compiled object code, generated documentation,
      and conversions to other media types.

      "Work" shall mean the work of authorship, whether in Source or
      Object form, made available under the License, as indicated by a
      copyright notice that is included in or attached to the work
      (an example is provided in the Appendix below).

      "Derivative Works" shall mean any work, whether in Source or Object
      form, that is based on (or derived from) the Work and for which the
      editorial revisions, annotations, elaborations, or other modifications
      represent, as a whole, an original work of authorship. For the purposes
      of this License, Derivative Works shall not include works that remain
      separable from, or merely link (or bind by name) to the interfaces of,
      the Work and Derivative Works thereof.

      "Contribution" shall mean any work of authorship, including
      the original version of the Work and any modifications or additions
      to that Work or Derivative Works thereof, that is intentionally
      submitted to Licensor for inclusion in the Work by the copyright owner
      or by an individual or Legal Entity authorized to submit on behalf of
      the copyright owner. For the purposes of this definition, "submitted"
      means any form of electronic, verbal, or written communication sent
      to the Licensor or its representatives, including but not limited to
      communication on electronic mailing lists, source code control systems,
      and issue tracking systems that are managed by, or on behalf of, the
      Licensor for the purpose of discussing and improving the Work, but
      excluding communication that is conspicuously marked or otherwise
      designated in writing by the copyright owner as "Not a Contribution."

      "Contributor" shall mean Licensor and any individual or Legal Entity
      on behalf of whom a Contribution has been received by Licensor and
      subsequently incorporated within the Work.

   2. Grant of Copyright License. Subject to the terms and conditions of
      this License, each Contributor hereby grants to You a perpetual,
      worldwide, non-exclusive, no-charge, royalty-free, irrevocable
      copyright license to reproduce, prepare Derivative Works of,
      publicly display, publicly perform, sublicense, and distribute the
      Work and such Derivative Works in Source or Object form.

   3. Grant of Patent License. Subject to the terms and conditions of
      this License, each Contributor hereby grants to You a perpetual,
      worldwide, non-exclusive, no-charge, royalty-free, irrevocable
      (except as stated in this section) patent license to make, have made,
      use, offer to sell, sell, import, and otherwise transfer the Work,
      where such license applies only to those patent claims licensable
      by such Contributor that are necessarily infringed by their
      Contribution(s) alone or by combination of their Contribution(s)
      with the Work to which such Contribution(s) was submitted. If You
      institute patent litigation against any entity (including a
      cross-claim or counterclaim in a lawsuit) alleging that the Work
      or a Contribution incorporated within the Work constitutes direct
      or contributory patent infringement, then any patent licenses
      granted to You under this License for that Work shall terminate
      as of the date such litigation is filed.

   4. Redistribution. You may reproduce and distribute copies of the
      Work or Derivative Works thereof in any medium, with or without
      modifications, and in Source or Object form, provided that You
      meet the following conditions:

      (a) You must give any other recipients of the Work or
          Derivative Works a copy of this License; and

      (b) You must cause any modified files to carry prominent notices
          stating that You changed the files; and

      (c) You must retain, in the Source form of any Derivative Works
          that You distribute, all copyright, patent, trademark, and
          attribution notices from the Source form of the Work,
          excluding those notices that do not pertain to any part of
          the Derivative Works; and

      (d) If the Work includes a "NOTICE" text file as part of its
          distribution, then any Derivative Works that You distribute must
          include a readable copy of the attribution notices contained
          within such NOTICE file, excluding those notices that do not
          pertain to any part of the Derivative Works, in at least one
          of the following places: within a NOTICE text file distributed
          as part of the Derivative Works; within the Source form or
          documentation, if provided along with the Derivative Works; or,
          within a display generated by the Derivative Works, if and
          wherever such third-party notices normally appear. The contents
          of the NOTICE file are for informational purposes only and
          do not modify the License. You may add Your own attribution
          notices within Derivative Works that You distribute, alongside
          or as an addendum to the NOTICE text from the Work, provided
          that such additional attribution notices cannot be construed
          as modifying the License.

      You may add Your own copyright statement to Your modifications and
      may provide additional or different license terms and conditions
      for use, reproduction, or distribution of Your modifications, or
      for any such Derivative Works as a whole, provided Your use,
      reproduction, and distribution of the Work otherwise complies with
      the conditions stated in this License.

   5. Submission of Contributions. Unless You explicitly state otherwise,
      any Contribution intentionally submitted for inclusion in the Work
      by You to the Licensor shall be under the terms and conditions of
      this License, without any additional terms or conditions.
      Notwithstanding the above, nothing herein shall supersede or modify
      the terms of any separate license agreement you may have executed
      with Licensor regarding such Contributions.

   6. Trademarks. This License does not grant permission to use the trade
      names, trademarks, service marks, or product names of the Licensor,
      except as required for reasonable and customary use in describing the
      origin of the Work and reproducing the content of the NOTICE file.

   7. Disclaimer of Warranty. Unless required by applicable law or
      agreed to in writing, Licensor provides the Work (and each
      Contributor provides its Contributions) on an "AS IS" BASIS,
      WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or
      implied, including, without limitation, any warranties or conditions
      of TITLE, NON-INFRINGEMENT, MERCHANTABILITY, or FITNESS FOR A
      PARTICULAR PURPOSE. You are solely responsible for determining the
      appropriateness of using or redistributing the Work and assume any
      risks associated with Your exercise of permissions under this License.

   8. Limitation of Liability. In no event and under no legal theory,
      whether in tort (including negligence), contract, or otherwise,
      unless required by applicable law (such as deliberate and grossly
      negligent acts) or agreed to in writing, shall any Contributor be
      liable to You for damages, including any direct, indirect, special,
      incidental, or consequential damages of any character arising as a
      result of this License or out of the use or inability to use the
      Work (including but not limited to damages for loss of goodwill,
      work stoppage, computer failure or malfunction, or any and all
      other commercial damages or losses), even if such Contributor
      has been advised of the possibility of such damages.

   9. Accepting Warranty or Additional Liability. While redistributing
      the Work or Derivative Works thereof, You may choose to offer,
      and charge a fee for, acceptance of support, warranty, indemnity,
      or other liability obligations and/or rights consistent with this
      License. However, in accepting such obligations, You may act only
      on Your own behalf and on Your sole responsibility, not on behalf
      of any other Contributor, and only if You agree to indemnify,
      defend, and hold each Contributor harmless for any liability
      incurred by, or claims asserted against, such Contributor by reason
      of your accepting any such warranty or additional liability.

   END OF TERMS AND CONDITIONS

```

## BouncyCastle license

```
Copyright (c) 2000-2015 The Legion of the Bouncy Castle Inc. (http://www.bouncycastle.org)

Permission is hereby granted, free of charge, to any person obtaining a copy of this software and
associated documentation files (the "Software"), to deal in the Software without restriction,
including without limitation the rights to use, copy, modify, merge, publish, distribute, sublicense,
and/or sell copies of the Software, and to permit persons to whom the Software is furnished to do so,
subject to the following conditions:

The above copyright notice and this permission notice shall be included in all copies or substantial
portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR IMPLIED, INCLUDING BUT NOT
LIMITED TO THE WARRANTIES OF MERCHANTABILITY, FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN
NO EVENT SHALL THE AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR IN CONNECTION WITH THE
SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
```

## Roboto

The Flutter runtime ships Roboto (`runtime/<rev>/fonts/Roboto-*.ttf`, copied from the Flutter
SDK's `material_fonts` cache), because Android apps expect it as the system font. Roboto is
Copyright Google LLC, licensed under the Apache License, Version 2.0 (text in the AOSP notice above).

## stb_vorbis

denizen-art decodes Ogg Vorbis (MediaPlayer, SoundPool) with stb_vorbis v1.25 by Sean Barrett,
vendored unmodified as `lanej/launcher/third_party/stb_vorbis.c` from
https://github.com/nothings/stb at commit 033efa1bcb750136ac98e997d53833b758e0089b
(SHA-256 of the file: 97a8febc738e6a29fafc8d8bc557c7f17ad3db7ba6544485f59395cc6008b764). It is
offered under the MIT License or as public domain (the Unlicense); Denizen uses it under the MIT
License:

```
Copyright (c) 2017 Sean Barrett

Permission is hereby granted, free of charge, to any person obtaining a copy of this software and
associated documentation files (the "Software"), to deal in the Software without restriction,
including without limitation the rights to use, copy, modify, merge, publish, distribute, sublicense,
and/or sell copies of the Software, and to permit persons to whom the Software is furnished to do so,
subject to the following conditions:

The above copyright notice and this permission notice shall be included in all copies or substantial
portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR IMPLIED, INCLUDING BUT NOT
LIMITED TO THE WARRANTIES OF MERCHANTABILITY, FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN
NO EVENT SHALL THE AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR IN CONNECTION WITH THE
SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
```
