/*
 * CipherDrop client-side crypto.
 *
 * Zero-knowledge: the file is encrypted in the browser with a random key using
 * libsodium's secretstream (XChaCha20-Poly1305, chunked authenticated
 * encryption). The key never leaves the browser except inside the URL fragment
 * of the share link, which browsers never send to the server.
 *
 * Stored payload wire format:
 *   [ secretstream header (24 bytes) ]
 *   then, repeated per chunk:
 *     [ 4-byte big-endian ciphertext length ][ ciphertext chunk ]
 * The final chunk carries the secretstream FINAL tag, which also guarantees the
 * stream was not truncated.
 */
window.CipherDrop = (function () {
    "use strict";

    const PLAINTEXT_CHUNK = 64 * 1024; // 64 KiB per secretstream message
    const b64 = () => sodium.base64_variants.URLSAFE_NO_PADDING;

    function u32be(n) {
        return new Uint8Array([(n >>> 24) & 0xff, (n >>> 16) & 0xff, (n >>> 8) & 0xff, n & 0xff]);
    }

    /* Incremental exact-length reader over a fetch ReadableStream. */
    function byteReader(reader) {
        let buf = new Uint8Array(0);
        let done = false;
        async function fill() {
            const r = await reader.read();
            if (r.done) { done = true; return; }
            const merged = new Uint8Array(buf.length + r.value.length);
            merged.set(buf);
            merged.set(r.value, buf.length);
            buf = merged;
        }
        return {
            // Returns exactly n bytes, or null on a clean end-of-stream at a boundary.
            async readExactly(n) {
                while (buf.length < n) {
                    if (done) {
                        if (buf.length === 0) return null;
                        throw new Error("Unexpected end of stream");
                    }
                    await fill();
                }
                const out = buf.slice(0, n);
                buf = buf.slice(n);
                return out;
            }
        };
    }

    /* Encrypts a File and streams it to the server. Returns the share link.
       `options.authToken` (optional) is sent as a Bearer token for the upload. */
    async function encryptAndUpload(file, options) {
        await sodium.ready;
        const key = sodium.crypto_secretstream_xchacha20poly1305_keygen();
        const init = sodium.crypto_secretstream_xchacha20poly1305_init_push(key);
        const state = init.state;
        const TAG_MESSAGE = sodium.crypto_secretstream_xchacha20poly1305_TAG_MESSAGE;
        const TAG_FINAL = sodium.crypto_secretstream_xchacha20poly1305_TAG_FINAL;

        const parts = [init.header];
        const total = file.size;

        if (total === 0) {
            const c = sodium.crypto_secretstream_xchacha20poly1305_push(state, new Uint8Array(0), null, TAG_FINAL);
            parts.push(u32be(c.length), c);
        } else {
            let offset = 0;
            while (offset < total) {
                const end = Math.min(offset + PLAINTEXT_CHUNK, total);
                const plain = new Uint8Array(await file.slice(offset, end).arrayBuffer());
                const tag = end >= total ? TAG_FINAL : TAG_MESSAGE;
                const c = sodium.crypto_secretstream_xchacha20poly1305_push(state, plain, null, tag);
                parts.push(u32be(c.length), c);
                offset = end;
            }
        }

        const payload = new Blob(parts, { type: "application/octet-stream" });
        const headers = { "Content-Type": "application/octet-stream" };
        if (options && options.authToken) {
            headers["Authorization"] = "Bearer " + options.authToken;
        }
        if (options && options.notifyEmail) {
            headers["X-Notify-Email"] = options.notifyEmail;
        }
        const resp = await fetch("/api/v1/upload", {
            method: "POST",
            headers: headers,
            body: payload
        });
        if (!resp.ok) throw new Error("Upload failed: HTTP " + resp.status);
        const data = await resp.json();

        const keyB64 = sodium.to_base64(key, b64());
        const nameB64 = sodium.to_base64(sodium.from_string(file.name), b64());
        // fileId is not secret; the key (and filename) live in the fragment only.
        const link = location.origin + "/download.html#" + data.fileId + ":" + keyB64 + ":" + nameB64;
        return { fileId: data.fileId, expiresAt: data.expiresAt, link: link };
    }

    /* Fetches and decrypts a file. Returns a Blob of the plaintext. */
    async function fetchAndDecrypt(fileId, keyB64) {
        await sodium.ready;
        const key = sodium.from_base64(keyB64, b64());
        const resp = await fetch("/api/v1/download/" + fileId);
        if (!resp.ok) throw new Error("Download failed: HTTP " + resp.status);

        const br = byteReader(resp.body.getReader());
        const HEADERBYTES = sodium.crypto_secretstream_xchacha20poly1305_HEADERBYTES;
        const TAG_FINAL = sodium.crypto_secretstream_xchacha20poly1305_TAG_FINAL;

        const header = await br.readExactly(HEADERBYTES);
        if (!header) throw new Error("Empty stream");
        const state = sodium.crypto_secretstream_xchacha20poly1305_init_pull(header, key);

        const parts = [];
        for (;;) {
            const lenBytes = await br.readExactly(4);
            if (lenBytes === null) break; // clean EOF
            const len = lenBytes[0] * 16777216 + lenBytes[1] * 65536 + lenBytes[2] * 256 + lenBytes[3];
            const chunk = await br.readExactly(len);
            if (chunk === null) throw new Error("Unexpected end of stream");
            const res = sodium.crypto_secretstream_xchacha20poly1305_pull(state, chunk);
            if (!res) throw new Error("Decryption failed (wrong key or tampered data)");
            parts.push(res.message);
            if (res.tag === TAG_FINAL) break;
        }
        return new Blob(parts, { type: "application/octet-stream" });
    }

    /* Parses a share-link fragment: "fileId:keyB64:nameB64". */
    async function parseFragment(hash) {
        await sodium.ready;
        const raw = (hash || "").replace(/^#/, "");
        const bits = raw.split(":");
        if (bits.length < 2) throw new Error("Invalid link");
        const fileId = bits[0];
        const keyB64 = bits[1];
        let name = "cipherdrop-download.bin";
        if (bits[2]) {
            name = sodium.to_string(sodium.from_base64(bits[2], b64()));
        }
        return { fileId, keyB64, name };
    }

    /* Prompts the browser to save a Blob under the given filename. */
    function save(blob, filename) {
        const url = URL.createObjectURL(blob);
        const a = document.createElement("a");
        a.href = url;
        a.download = filename;
        document.body.appendChild(a);
        a.click();
        a.remove();
        setTimeout(() => URL.revokeObjectURL(url), 10000);
    }

    return { encryptAndUpload, fetchAndDecrypt, parseFragment, save };
})();
