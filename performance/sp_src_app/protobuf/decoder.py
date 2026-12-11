import gzip
import json
import sys

from pathlib import Path

from .errors import ProtobufDecodeError
from .schema import SCHEMAS, MESSAGE_FIELDS, ENUMS
from .wire import (
    WireField,
    parse_fields,
    decode_fixed64,
    decode_packed_varints,
    decode_packed_doubles,
)


MAX_PROFILE_SIZE = 256 * 1024 * 1024
MAX_NESTING_DEPTH = 64


def _signed(value: int, bits: int) -> int:
    sign_bit = 1 << (bits - 1)

    if value & sign_bit:
        return value - (1 << bits)

    return value


def _decode_string(data: bytes):
    try:
        return data.decode("utf-8")
    except UnicodeDecodeError:
        return {"_raw_hex": data.hex()}


def _decode_map_entry(data: bytes, value_kind: str, depth: int):
    entry = parse_fields(data)

    key = ""
    value = None

    for field in entry:
        if field.number == 1:
            if field.wire_type != 2:
                raise ProtobufDecodeError("Invalid map key.")

            key = _decode_string(field.value)

        elif field.number == 2:
            if value_kind == "string":
                if field.wire_type != 2:
                    raise ProtobufDecodeError("Invalid map string value.")

                value = _decode_string(field.value)

            elif value_kind == "message":
                if field.wire_type != 2:
                    raise ProtobufDecodeError("Invalid map message value.")

                value = {"_raw_hex": field.value.hex()}

    return key, value


def _decode_map_int32_message(
    data: bytes,
    message_name: str,
    field_name: str,
    depth: int,
):
    entry = parse_fields(data)

    key = 0
    value = None

    for field in entry:
        if field.number == 1:
            if field.wire_type != 0:
                raise ProtobufDecodeError("Invalid integer map key.")

            key = _signed(field.value, 32)

        elif field.number == 2:
            if field.wire_type != 2:
                raise ProtobufDecodeError("Invalid map message value.")

            nested_name = MESSAGE_FIELDS.get(
                (message_name, field_name)
            )

            if nested_name is None:
                value = {"_raw_hex": field.value.hex()}
            else:
                value = decode_message(
                    field.value,
                    nested_name,
                    depth + 1,
                )

    return str(key), value


def _decode_scalar(field: WireField, kind: str):
    if kind in ("int32", "int64", "uint32", "enum"):
        if field.wire_type != 0:
            raise ProtobufDecodeError(
                f"Expected varint for {kind}, got wire type {field.wire_type}."
            )

        if kind == "int32":
            return _signed(field.value, 32)

        if kind == "int64":
            return _signed(field.value, 64)

        if kind == "uint32":
            return field.value & 0xFFFFFFFF
        return field.value

    if kind == "string":
        if field.wire_type != 2:
            raise ProtobufDecodeError("Expected length-delimited string.")

        return _decode_string(field.value)

    if kind == "double":
        if field.wire_type != 1:
            raise ProtobufDecodeError("Expected 64-bit double.")

        return decode_fixed64(field.value)

    raise ProtobufDecodeError(f"Unsupported scalar kind: {kind}")


def _decode_known_value(
    message_name: str,
    field_name: str,
    field: WireField,
    kind: str,
    depth: int,
):
    if kind == "message":
        if field.wire_type != 2:
            raise ProtobufDecodeError("Expected nested message.")

        nested_name = MESSAGE_FIELDS.get((message_name, field_name))

        if nested_name is None:
            return {"_raw_hex": field.value.hex()}

        return decode_message(
            field.value,
            nested_name,
            depth + 1,
        )

    if kind == "raw_message":
        if field.wire_type != 2:
            raise ProtobufDecodeError("Expected length-delimited message.")

        return {"_raw_hex": field.value.hex()}

    if kind == "map_string_string":
        if field.wire_type != 2:
            raise ProtobufDecodeError("Expected map entry.")

        return _decode_map_entry(field.value, "string", depth)

    if kind == "map_string_message":
        if field.wire_type != 2:
            raise ProtobufDecodeError("Expected map entry.")

        return _decode_map_entry(field.value, "message", depth)

    if kind == "map_int32_message":
        if field.wire_type != 2:
            raise ProtobufDecodeError("Expected map entry.")

        return _decode_map_int32_message(
            field.value,
            message_name,
            field_name,
            depth,
        )

    value = _decode_scalar(field, kind)

    if kind == "enum":
        enum_values = ENUMS.get((message_name, field_name), {})
        return enum_values.get(value, f"UNKNOWN_{value}")

    return value


def _decode_unknown(field: WireField):
    value = field.value

    if isinstance(value, bytes):
        value = value.hex()

    return {
        "number": field.number,
        "wire_type": field.wire_type,
        "value": value,
    }


def decode_message(
    data: bytes,
    message_name: str,
    depth: int = 0,
) -> dict:
    if depth > MAX_NESTING_DEPTH:
        raise ProtobufDecodeError("Maximum message nesting depth exceeded.")

    schema = SCHEMAS.get(message_name)

    if schema is None:
        raise ProtobufDecodeError(
            f"No schema is registered for message: {message_name}"
        )

    result = {}
    unknown_fields = []

    for field in parse_fields(data):
        spec = schema.get(field.number)

        if spec is None:
            unknown_fields.append(_decode_unknown(field))
            continue

        value = spec

        if value.repeated and value.kind == "int32" and field.wire_type == 2:
            decoded_values = [
                _signed(item, 32)
                for item in decode_packed_varints(field.value)
            ]

            result.setdefault(value.name, []).extend(decoded_values)
            continue


        if value.repeated and value.kind == "int64" and field.wire_type == 2:
            decoded_values = [
                _signed(item, 64)
                for item in decode_packed_varints(field.value)
            ]

            result.setdefault(value.name, []).extend(decoded_values)
            continue

        if value.repeated and value.kind == "uint32" and field.wire_type == 2:
            decoded_values = [
                item & 0xFFFFFFFF
                for item in decode_packed_varints(field.value)
            ]

            result.setdefault(value.name, []).extend(decoded_values)
            continue
        
        if value.repeated and value.kind == "double" and field.wire_type == 2:
            result.setdefault(value.name, []).extend(
                decode_packed_doubles(field.value)
            )
            continue

        decoded = _decode_known_value(
            message_name,
            value.name,
            field,
            value.kind,
            depth,
        )

        if value.kind.startswith("map_"):
            key, map_value = decoded
            result.setdefault(value.name, {})[key] = map_value

        elif value.repeated:
            result.setdefault(value.name, []).append(decoded)

        else:
            result[value.name] = decoded

    if unknown_fields:
        result["_unknown_fields"] = unknown_fields

    return result


def _decompress_if_needed(data: bytes) -> bytes:
    if not data.startswith(b"\x1f\x8b"):
        return data

    try:
        import io

        with gzip.GzipFile(fileobj=io.BytesIO(data)) as stream:
            decompressed = stream.read(MAX_PROFILE_SIZE + 1)

    except OSError as exc:
        raise ProtobufDecodeError(
            f"Could not decompress profile: {exc}"
        ) from exc

    if len(decompressed) > MAX_PROFILE_SIZE:
        raise ProtobufDecodeError(
            "Decompressed profile exceeds the size limit."
        )

    return decompressed


def decode_sampler_bytes(data: bytes) -> dict:
    if not isinstance(data, bytes):
        raise TypeError("Profile data must be bytes.")

    if len(data) > MAX_PROFILE_SIZE:
        raise ProtobufDecodeError("Profile exceeds the size limit.")

    data = _decompress_if_needed(data)

    return decode_message(data, "SamplerData")


def decode_sampler_file(path: str | Path) -> dict:
    path = Path(path)

    if not path.is_file():
        raise FileNotFoundError(f"Profile file not found: {path}")

    if path.stat().st_size > MAX_PROFILE_SIZE:
        raise ProtobufDecodeError("Profile exceeds the size limit.")

    data = path.read_bytes()

    return decode_sampler_bytes(data)


if __name__ == "__main__":
    if len(sys.argv) != 2:
        print("Usage: python -m sp_src_app.protobuf.decoder <profile.sparkprofile>")
        raise SystemExit(2)

    try:
        result = decode_sampler_file(sys.argv[1])
        print(json.dumps(result, indent=2, ensure_ascii=False))

    except (OSError, ProtobufDecodeError) as exc:
        print(f"SP-SRC decoder error: {exc}", file=sys.stderr)
        raise SystemExit(1)