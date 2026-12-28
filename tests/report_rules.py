"""Run against a fresh local Firestore emulator on port 18435 with firestore.rules."""
import base64
import hashlib
import json
import time
import urllib.error
import urllib.request
import uuid

BASE = "projects/demo-dishly/databases/(default)/documents"
URL = "http://127.0.0.1:18435/v1/" + BASE
suffix = uuid.uuid4().hex[:10]
user, author = "test" + suffix, "chef" + suffix


def token(uid, admin=False):
    def encode(obj):
        return base64.urlsafe_b64encode(json.dumps(obj).encode()).decode().rstrip("=")
    now = int(time.time())
    return encode({"alg": "none"}) + "." + encode({
        "admin": admin, "sub": uid, "user_id": uid, "email_verified": True, "iat": now, "exp": now + 3600,
        "aud": "demo-dishly", "iss": "https://securetoken.google.com/demo-dishly"}) + "."


def call(path, uid, data=None, denied=False):
    req = urllib.request.Request(URL + path, None if data is None else json.dumps(data).encode(),
                                 {"Content-Type": "application/json", "Authorization": "Bearer " + uid})
    try:
        with urllib.request.urlopen(req, timeout=10) as response:
            response.read()
    except urllib.error.HTTPError as err:
        if denied and err.code == 403:
            return
        raise AssertionError(err.read().decode()) from err
    assert not denied, "Expected permission denied for " + path


def write(path, fields, timestamp=None):
    doc = {"name": BASE + "/" + path, "fields": {
        k: {"stringValue": v} if isinstance(v, str) else v for k, v in fields.items()}}
    op = {"update": doc}
    if timestamp:
        op["updateTransforms"] = [{"fieldPath": timestamp, "setToServerValue": "REQUEST_TIME"}]
    return op


def commit(uid, *ops, denied=False):
    call(":commit", uid, {"writes": ops}, denied)


photo = {"bytesValue": "YWJj"}
hash_id = hashlib.sha256(b"abc").hexdigest()
commit("owner", write("profiles/" + user, {"username": user}),
       write("profiles/" + author, {"username": author, "photo": photo}),
       write("recipes/lemon-chicken-orzo/comments/" + suffix, {
           "uid": author, "author": author, "text": "text",
           "photos": {"arrayValue": {"values": [{"bytesValue": "YWJk"}, photo]}}}))
commit(token(author), write("avatars/" + author, {"photo": photo}))
call("/profiles/" + author, token(user), denied=True)
call("/avatars/" + author, token(user))
commit(token(author), write("avatars/" + author, {"photo": photo, "bio": "private"}), denied=True)


def submit(kind, key, preview, owner="", comment="", uid=user, denied=False, name=None, recipe_id="lemon-chicken-orzo"):
    rid = uuid.uuid4().hex
    commit(token(uid), write("reports/" + rid, {
        "reporterId": uid, "reporterName": name or uid, "targetType": kind, "targetId": key, "targetOwnerId": owner,
        "commentId": comment, "recipeId": recipe_id, "contentPreview": preview,
        "reason": "SPAM", "description": "", "status": "NEW"}, "createdAt"),
        write("profiles/" + uid + "/reportKeys/" + key, {"id": rid}), denied=denied)
    return rid


recipe = ("RECIPE", "recipe-lemon-chicken-orzo", "Lemon Chicken & Orzo")
submit(*recipe, name=author, denied=True)
rid = submit(*recipe)
submit(*recipe, denied=True)
call("/reports/" + rid, token(user))
call("/reports/" + rid, token(author), denied=True)
for status in ["ACCEPTED", "REJECTED", "WITHDRAWN"]:
    op = write("reports/" + rid, {"status": status}, "withdrawnAt")
    op["updateMask"] = {"fieldPaths": ["status"]}
    commit(token(user), op, denied=status != "WITHDRAWN")
    if status == "WITHDRAWN":
        commit(token(user), op, denied=True)
        break
for decision in ["ACCEPTED", "REJECTED"]:
    decided_id = submit(*recipe)
    decision_op = write("reports/" + decided_id, {"status": decision}, "resolvedAt")
    decision_op["updateMask"] = {"fieldPaths": ["status"]}
    commit("owner", decision_op)
    withdraw = write("reports/" + decided_id, {"status": "WITHDRAWN"}, "withdrawnAt")
    withdraw["updateMask"] = {"fieldPaths": ["status"]}
    commit(token(user), withdraw, denied=True)

cover_id = submit("RECIPE_PHOTO", "cover-lemon-chicken-orzo-v1", recipe[2])
comment = ("COMMENT", "comment-" + suffix, "text", author, suffix)
submit(*comment, uid=author, denied=True)
comment_id = submit(*comment)
attachment_id = submit("COMMENT_PHOTO", "attachment-" + suffix + "-" + hash_id, author, author, suffix)
submit("PROFILE_PHOTO", "avatar-" + author + "-invalid", author, author, denied=True)
avatar_id = submit("PROFILE_PHOTO", "avatar-" + author + "-" + hash_id, author, author)
admin = "admin" + suffix
commit("owner", write("profiles/" + admin, {"username": admin}))
moderator = token(admin, True)
call("/reports/" + comment_id, moderator)
call("/reports/" + rid, moderator, denied=True)
call("/profiles/" + author, moderator, denied=True)
query = {"structuredQuery": {"from": [{"collectionId": "reports"}], "where": {"fieldFilter": {
    "field": {"fieldPath": "status"}, "op": "IN",
    "value": {"arrayValue": {"values": [{"stringValue": value}
                                         for value in ("NEW", "ACCEPTED", "REJECTED")]}}}}}}
call(":runQuery", moderator, query)
call(":runQuery", token(user), query, denied=True)


def decision(report_id, remove=False, reject=None):
    fields = {"status": "REJECTED" if reject is not None else "ACCEPTED",
              "resolvedBy": admin, "removed": {"booleanValue": remove}}
    if reject is not None:
        fields["rejectionReason"] = reject
    op = write("reports/" + report_id, fields, "resolvedAt")
    op["updateMask"] = {"fieldPaths": list(fields)}
    return op


def removal(report_id, key):
    return decision(report_id, True), write("moderation/" + key, {"reportId": report_id})


def delete(path):
    return {"delete": BASE + "/" + path}


commit(moderator, decision(rid), denied=True)
report_id = submit(*recipe)
commit(token(admin), decision(report_id), denied=True)
commit(moderator, decision(report_id, reject="   "), denied=True)
commit(moderator, decision(report_id, True, "reason"), denied=True)
commit(moderator, decision(report_id, reject="reason"))
commit(moderator, decision(report_id), denied=True)
commit(moderator, decision(submit(*recipe)))

path = "recipes/lemon-chicken-orzo/comments/" + suffix
second = "creamy-tomato-pasta"
second_path = "recipes/" + second + "/comments/" + suffix
commit(token(author), write(second_path, {"uid": author, "author": author, "text": "text",
       "parent": "", "photos": {"arrayValue": {"values": []}}}, "created"))
rating = "recipes/" + second + "/ratings/" + user
commit(token(user), write(rating, {"stars": {"integerValue": "5"}}), denied=True)
commit(token(user), write(rating, {"stars": {"integerValue": "5"}}, "ratedAt"))
submit(*comment, recipe_id=second, denied=True)
second_key = "comment-" + second + ":" + suffix
second_id = submit("COMMENT", second_key, "text", author, suffix, recipe_id=second)
commit(moderator, *removal(second_id, second_key), delete(path), denied=True)
commit(moderator, *removal(second_id, second_key), delete(second_path))
call("/" + path, token(user))
submit("RECIPE", "recipe-" + second, recipe[2], recipe_id=second, denied=True)
submit("RECIPE", "recipe-" + second, "Creamy Tomato Pasta", recipe_id=second)

commit(moderator, delete(path), denied=True)
commit(moderator, decision(comment_id, True), denied=True)
commit(moderator, *removal(comment_id, "comment-" + suffix), denied=True)
photos = write(path, {"photos": {"arrayValue": {"values": [photo]}}})
photos["updateMask"] = {"fieldPaths": ["photos"]}
commit(moderator, *removal(attachment_id, "comment-" + suffix), photos, denied=True)
photos["update"]["fields"]["photos"]["arrayValue"]["values"] = [{"bytesValue": "YWJk"}]
commit(moderator, *removal(attachment_id, "comment-" + suffix), photos)
text_update = write(path, {"text": "Changed"})
text_update["updateMask"] = {"fieldPaths": ["text"]}
commit("owner", text_update)
commit(moderator, *removal(comment_id, "comment-" + suffix), delete(path), denied=True)
text_update["update"]["fields"]["text"]["stringValue"] = "text"
commit("owner", text_update)
commit(moderator, *removal(comment_id, "comment-" + suffix), delete(path))

profile = write("profiles/" + author, {})
profile["updateMask"] = {"fieldPaths": ["photo"]}
commit(moderator, *removal(avatar_id, "avatar-" + author), delete("avatars/" + author), denied=True)
commit("owner", write("avatars/" + author, {"photo": {"bytesValue": "YWJk"}}))
commit(moderator, *removal(avatar_id, "avatar-" + author), delete("avatars/" + author), profile, denied=True)
commit("owner", write("avatars/" + author, {"photo": photo}))
commit(moderator, *removal(avatar_id, "avatar-" + author), delete("avatars/" + author), profile)
commit(moderator, *removal(cover_id, "cover-lemon-chicken-orzo-v1"))
submit("RECIPE_PHOTO", "cover-lemon-chicken-orzo-v1", recipe[2], denied=True)
commit(moderator, *removal(submit(*recipe), recipe[1]))
call("/moderation/" + recipe[1], token(user))
submit(*recipe, denied=True)
commit("owner", delete("moderation/" + recipe[1]), delete("moderation/cover-lemon-chicken-orzo-v1"))
print("User and admin report rules passed")
