# Karinkuttikkavu Temple Kuri — Admin & Member User Guide

## For Committee Admins & Treasurers
1. **Dashboard**: Track total members, active Kuris, total verified collections, pending dues, overdue installments, and M1–M6 financial trends. Quick shortcuts open Collection Entry, Narukkeduppu Draw, Announcements, and the Monthly Calendar.
2. **Members & KYC**:
   - Approve or reject pending devotee registrations (`KKT-XXXX`).
   - Edit Nominee details (`nomineeName`, `nomineeRelation`, `nomineePhone`), masked ID proof (`Aadhaar` / `Voter ID` / `PAN` / `DL`), and attach KYC photos via Android Photo Picker.
   - Bulk import members using **Import CSV** (`Name,Phone,NameMl,House,Email,Nominee`).
3. **Kuri Groups & Narukkeduppu Draw**:
   - Configure total Kuri sala, monthly installment, duration, collection day, **grace days**, **late fee**, and **max advance months**.
   - Check the live **Eligibility Roster** before spinning the draw—prized tokens, inactive members, and members with overdue prior installments are automatically excluded with explicit reasons.
4. **Collections, Proofs, QR Verification & Maker-Checker**:
   - Record full, partial, or multi-month advance payments plus optional late fees.
   - Payments equal to or above the Studio **Maker-Checker Threshold** (or payouts/reconciliations when flagged) automatically enter the **Approvals & Sync** dual-control queue so a second committee officer must approve before ledger mutation.
   - When offline, collections and cashbook entries queue locally in **Room SQLite**. Upon reconnection, tap **Sync**; if the server enrollment changed while offline, choose **Keep Server** or **Force Local**.
   - Open any receipt to view its embedded **ZXing QR Code** or verify a receipt string using **Verify QR**.
5. **No-Code Super Admin Studio** (Settings -> *Open No-Code Super Admin Studio*):
   - **Roles & Invites**: Define custom RBAC roles, toggle 11 granular permissions, and issue single-use committee setup codes.
   - **Dynamic Forms**: Add text, number, or dropdown custom fields with required/min-length validation and conditional rules (e.g., show UPI App dropdown when `paymentMode = UPI`).
   - **Templates & Labels**: Customize bilingual temple headers/footers, QR embedding, reminder/draw message templates, and custom UI label overrides. Previously issued receipts preserve their saved footer snapshot.
   - **Modules & Layout**: Toggle non-core modules (core `CORE_AUTH`, `CORE_LEDGER`, `CORE_AUDIT` remain locked) and reorder Admin navigation tabs and Dashboard widgets.
   - **Themes, Rules & System Monitor**: Switch between *Kerala Royal Blue*, *Deep Sandalwood*, and *Temple Emerald* presets; edit Maker-Checker rules; run the **100% Ledger Integrity Audit**; export full JSON backups; and **Preview**, **Publish**, or **Rollback** configuration versions.

---

## For Temple Members (Devotees)
1. **Sign In & Register**: Sign in with Google, enter your name, phone, house name, optional nominee, and preferred language (English or മലയാളം). Your portal unlocks once verified by the temple committee.
2. **My Kuri Passbook**: View total paid, remaining balance, next payment due date, and monthly progress across every enrolled token.
3. **Submit Payment Proof**: Tap **Submit Payment Proof** on any Kuri card to upload a UPI/Bank receipt screenshot and UTR reference for committee verification.
4. **Digital QR Receipts & Draws**: View, download PDF, print, or share bilingual QR-verified receipts, check monthly Narukkeduppu winners, and enable **Elderly-Friendly Large Text** or **Biometric App Lock** in Settings.
