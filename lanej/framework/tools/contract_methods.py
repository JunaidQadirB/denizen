"""Methods added to the generated contract classes, keyed by the class's dotted path."""


def labels(table, custom=("TYPE_CUSTOM",), name="getTypeLabel"):
    """A getTypeLabel(Resources, int, CharSequence): the custom label, else the English one."""
    cases = "\n".join(f"                case {k}: return \"{v}\";" for k, v in table)
    cond = " || ".join(f"type == {c}" for c in custom)
    return f"""
            /** The custom label for {" and ".join(custom)}, else Android's English label for the type. */
            public static CharSequence {name}(android.content.res.Resources res, int type, CharSequence label) {{
                if (({cond}) && label != null && label.length() > 0) return label;
                switch (type) {{
{cases}
                    default: return \"{table[0][1]}\";
                }}
            }}
"""


METHODS = {
    "ContactsContract.Contacts": """
        /** The lookup URI of a contact: CONTENT_LOOKUP_URI/lookupKey/contactId; null without a key. */
        public static Uri getLookupUri(long contactId, String lookupKey) {
            if (lookupKey == null || lookupKey.isEmpty()) return null;
            return Uri.withAppendedPath(Uri.withAppendedPath(CONTENT_LOOKUP_URI, lookupKey), String.valueOf(contactId));
        }

        /** Null: the contacts provider here has no contacts to look up. */
        public static Uri getLookupUri(android.content.ContentResolver resolver, Uri contactUri) { return null; }

        /** Null: the contacts provider here has no contacts to look up. */
        public static Uri lookupContact(android.content.ContentResolver resolver, Uri lookupUri) { return null; }

        /** Null: there is no photo, as for a contact without one. */
        public static java.io.InputStream openContactPhotoInputStream(android.content.ContentResolver cr, Uri contactUri,
                boolean preferHighres) {
            return null;
        }

        public static java.io.InputStream openContactPhotoInputStream(android.content.ContentResolver cr, Uri contactUri) {
            return null;
        }
""",
    "ContactsContract.CommonDataKinds.Phone": labels([
        ("TYPE_HOME", "Home"), ("TYPE_MOBILE", "Mobile"), ("TYPE_WORK", "Work"), ("TYPE_FAX_WORK", "Work Fax"),
        ("TYPE_FAX_HOME", "Home Fax"), ("TYPE_PAGER", "Pager"), ("TYPE_OTHER", "Other"), ("TYPE_CALLBACK", "Callback"),
        ("TYPE_CAR", "Car"), ("TYPE_COMPANY_MAIN", "Company Main"), ("TYPE_ISDN", "ISDN"), ("TYPE_MAIN", "Main"),
        ("TYPE_OTHER_FAX", "Other Fax"), ("TYPE_RADIO", "Radio"), ("TYPE_TELEX", "Telex"), ("TYPE_TTY_TDD", "TTY TDD"),
        ("TYPE_WORK_MOBILE", "Work Mobile"), ("TYPE_WORK_PAGER", "Work Pager"), ("TYPE_ASSISTANT", "Assistant"),
        ("TYPE_MMS", "MMS")], custom=("TYPE_CUSTOM", "TYPE_ASSISTANT")),
    "ContactsContract.CommonDataKinds.Email": labels([
        ("TYPE_HOME", "Home"), ("TYPE_WORK", "Work"), ("TYPE_OTHER", "Other"), ("TYPE_MOBILE", "Mobile")]),
    "ContactsContract.CommonDataKinds.StructuredPostal": labels([
        ("TYPE_HOME", "Home"), ("TYPE_WORK", "Work"), ("TYPE_OTHER", "Other")]),
    "ContactsContract.CommonDataKinds.Im": labels([
        ("TYPE_HOME", "Home"), ("TYPE_WORK", "Work"), ("TYPE_OTHER", "Other")]) + labels([
        ("PROTOCOL_AIM", "AIM"), ("PROTOCOL_MSN", "Windows Live"), ("PROTOCOL_YAHOO", "Yahoo"),
        ("PROTOCOL_SKYPE", "Skype"), ("PROTOCOL_QQ", "QQ"), ("PROTOCOL_GOOGLE_TALK", "Hangouts"),
        ("PROTOCOL_ICQ", "ICQ"), ("PROTOCOL_JABBER", "Jabber"), ("PROTOCOL_NETMEETING", "NetMeeting")],
        custom=("PROTOCOL_CUSTOM",), name="getProtocolLabel"),
    "ContactsContract.CommonDataKinds.Organization": labels([
        ("TYPE_WORK", "Work"), ("TYPE_OTHER", "Other")]),
    "ContactsContract.CommonDataKinds.Relation": labels([
        ("TYPE_ASSISTANT", "Assistant"), ("TYPE_BROTHER", "Brother"), ("TYPE_CHILD", "Child"),
        ("TYPE_DOMESTIC_PARTNER", "Domestic Partner"), ("TYPE_FATHER", "Father"), ("TYPE_FRIEND", "Friend"),
        ("TYPE_MANAGER", "Manager"), ("TYPE_MOTHER", "Mother"), ("TYPE_PARENT", "Parent"), ("TYPE_PARTNER", "Partner"),
        ("TYPE_REFERRED_BY", "Referred by"), ("TYPE_RELATIVE", "Relative"), ("TYPE_SISTER", "Sister"),
        ("TYPE_SPOUSE", "Spouse")]),
    "ContactsContract.CommonDataKinds.Event": labels([
        ("TYPE_BIRTHDAY", "Birthday"), ("TYPE_ANNIVERSARY", "Anniversary"), ("TYPE_OTHER", "Other")]),
    "ContactsContract.CommonDataKinds.SipAddress": labels([
        ("TYPE_HOME", "Home"), ("TYPE_WORK", "Work"), ("TYPE_OTHER", "Other")]),
    "Telephony.Sms": """
        /** Null: no app here is the default SMS app. */
        public static String getDefaultSmsPackage(android.content.Context context) { return null; }
""",
    "Telephony.Threads": """
        /** As Android when the provider has no thread for the recipient and allocates none. */
        public static long getOrCreateThreadId(android.content.Context context, String recipient) {
            throw new IllegalArgumentException("Unable to find or allocate a thread ID.");
        }

        public static long getOrCreateThreadId(android.content.Context context, java.util.Set<String> recipients) {
            throw new IllegalArgumentException("Unable to find or allocate a thread ID.");
        }
""",
}
