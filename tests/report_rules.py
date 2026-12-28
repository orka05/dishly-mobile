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


def token(uid):
    def encode(obj):
        return base64.urlsafe_b64encode(json.dumps(obj).encode()).decode().rstrip("=")
    now = int(time.time())
    return encode({"alg": "none"}) + "." + encode({
        "sub": uid, "user_id": uid, "email_verified": True, "iat": now, "exp": now + 3600,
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


def submit(kind, key, preview, owner="", comment="", uid=user, denied=False):
    rid = uuid.uuid4().hex
    commit(token(uid), write("reports/" + rid, {
        "reporterId": uid, "targetType": kind, "targetId": key, "targetOwnerId": owner,
        "commentId": comment, "recipeId": "lemon-chicken-orzo", "contentPreview": preview,
        "reason": "SPAM", "description": "", "status": "NEW"}, "createdAt"),
        write("profiles/" + uid + "/reportKeys/" + key, {"id": rid}), denied=denied)
    return rid


recipe = ("RECIPE", "recipe-lemon-chicken-orzo", "Lemon Chicken & Orzo")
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

submit("RECIPE_PHOTO", "cover-lemon-chicken-orzo-v1", recipe[2])
comment = ("COMMENT", "comment-" + suffix, "text", author, suffix)
submit(*comment, uid=author, denied=True)
submit(*comment)
submit("COMMENT_PHOTO", "attachment-" + suffix + "-" + hash_id, author, author, suffix)
submit("PROFILE_PHOTO", "avatar-" + author + "-invalid", author, author, denied=True)
submit("PROFILE_PHOTO", "avatar-" + author + "-" + hash_id, author, author)
print("Report rules passed")
