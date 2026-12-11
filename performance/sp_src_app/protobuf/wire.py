import struct
from dataclasses import dataclass

from .errors import ProtobufDecodeError


MAX_FIELD_LENGTH = 64 * 1024 * 1024
MAX_FIELDS = 2_000_000


@dataclass(frozen=True)
class WireField:
    number: int
    wire_type: int
    value: int | bytes


def read_varint(data: bytes, offset: int) -> tuple[int, int]:
    """
    Read a Protobuf varint.

    Returns:
        (decoded_value, new_offset)
    """

    result = 0
    shift = 0

    for _ in range(10):
        if offset >= len(data):
            raise ProtobufDecodeError("Unexpected end of data inside varint.")

        byte = data[offset]
        offset += 1

        result |= (byte & 0x7F) << shift

        if not (byte & 0x80):
            return result, offset

        shift += 7

    raise ProtobufDecodeError("Varint exceeds the maximum 64-bit length.")


def parse_fields(data: bytes) -> list[WireField]:
    """
    Parse a complete Protobuf message into its raw fields.

    Supported wire types:
        0: Varint
        1: 64-bit
        2: Length-delimited
        5: 32-bit

    Groups (wire types 3 and 4) are intentionally rejected.
    """

    fields = []
    offset = 0

    while offset < len(data):
        if len(fields) >= MAX_FIELDS:
            raise ProtobufDecodeError("Message contains too many fields.")

        tag, offset = read_varint(data, offset)

        field_number = tag >> 3
        wire_type = tag & 0x07

        if field_number <= 0:
            raise ProtobufDecodeError("Invalid Protobuf field number.")

        if wire_type == 0:
            value, offset = read_varint(data, offset)

        elif wire_type == 1:
            end = offset + 8

            if end > len(data):
                raise ProtobufDecodeError("Truncated 64-bit field.")

            value = data[offset:end]
            offset = end

        elif wire_type == 2:
            length, offset = read_varint(data, offset)

            if length > MAX_FIELD_LENGTH:
                raise ProtobufDecodeError(
                    f"Field exceeds the {MAX_FIELD_LENGTH}-byte limit."
                )

            end = offset + length

            if end > len(data):
                raise ProtobufDecodeError("Truncated length-delimited field.")

            value = data[offset:end]
            offset = end

        elif wire_type == 5:
            end = offset + 4

            if end > len(data):
                raise ProtobufDecodeError("Truncated 32-bit field.")

            value = data[offset:end]
            offset = end

        else:
            raise ProtobufDecodeError(
                f"Unsupported Protobuf wire type: {wire_type}"
            )

        fields.append(
            WireField(
                number=field_number,
                wire_type=wire_type,
                value=value,
            )
        )

    return fields


def decode_fixed64(value: bytes) -> float:
    if len(value) != 8:
        raise ProtobufDecodeError("Invalid fixed64 value.")

    return struct.unpack("<d", value)[0]


def decode_fixed32(value: bytes) -> float:
    if len(value) != 4:
        raise ProtobufDecodeError("Invalid fixed32 value.")

    return struct.unpack("<f", value)[0]


def decode_packed_varints(data: bytes) -> list[int]:
    values = []
    offset = 0

    while offset < len(data):
        value, offset = read_varint(data, offset)
        values.append(value)

    return values


def decode_packed_doubles(data: bytes) -> list[float]:
    if len(data) % 8 != 0:
        raise ProtobufDecodeError(
            "Packed double field has an invalid byte length."
        )

    return [
        struct.unpack_from("<d", data, offset)[0]
        for offset in range(0, len(data), 8)
    ]