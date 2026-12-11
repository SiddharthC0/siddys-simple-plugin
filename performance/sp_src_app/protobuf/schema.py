
from dataclasses import dataclass


@dataclass(frozen=True)
class FieldSpec:
    name: str
    kind: str
    repeated: bool = False


SCHEMAS = {
    "SamplerData": {
        1: FieldSpec("metadata", "message"),
        2: FieldSpec("threads", "message", True),
        3: FieldSpec("class_sources", "map_string_string"),
        4: FieldSpec("method_sources", "map_string_string"),
        5: FieldSpec("line_sources", "map_string_string"),
        6: FieldSpec("time_windows", "int32", True),
        7: FieldSpec("time_window_statistics", "map_int32_message"),
        8: FieldSpec("channel_info", "raw_message"),
    },

    "SamplerMetadata": {
        1: FieldSpec("creator", "raw_message"),
        2: FieldSpec("start_time", "int64"),
        3: FieldSpec("interval", "int32"),
        4: FieldSpec("thread_dumper", "message"),
        5: FieldSpec("data_aggregator", "message"),
        6: FieldSpec("comment", "string"),
        7: FieldSpec("platform_metadata", "raw_message"),
        8: FieldSpec("platform_statistics", "raw_message"),
        9: FieldSpec("system_statistics", "raw_message"),
        10: FieldSpec("server_configurations", "map_string_string"),
        11: FieldSpec("end_time", "int64"),
        12: FieldSpec("number_of_ticks", "int32"),
        13: FieldSpec("sources", "map_string_message"),
        14: FieldSpec("extra_platform_metadata", "map_string_string"),
        15: FieldSpec("sampler_mode", "enum"),
        16: FieldSpec("sampler_engine", "enum"),
        17: FieldSpec("sampler_engine_version", "string"),
        18: FieldSpec("metrics", "message"),
    },

    "ThreadDumper": {
        1: FieldSpec("type", "enum"),
        2: FieldSpec("ids", "int64", True),
        3: FieldSpec("patterns", "string", True),
    },

    "DataAggregator": {
        1: FieldSpec("type", "enum"),
        2: FieldSpec("thread_grouper", "enum"),
        3: FieldSpec("tick_length_threshold", "int64"),
        4: FieldSpec("number_of_included_ticks", "int32"),
    },

    "ThreadNode": {
        1: FieldSpec("name", "string"),
        3: FieldSpec("children", "message", True),
        4: FieldSpec("times", "double", True),
        5: FieldSpec("children_refs", "int32", True),
    },

    "StackTraceNode": {
        3: FieldSpec("class_name", "string"),
        4: FieldSpec("method_name", "string"),
        5: FieldSpec("parent_line_number", "int32"),
        6: FieldSpec("line_number", "int32"),
        7: FieldSpec("method_desc", "string"),
        8: FieldSpec("times", "double", True),
        9: FieldSpec("children_refs", "int32", True),
    },

    "WindowStatistics": {
        1: FieldSpec("ticks", "int32"),
        2: FieldSpec("cpu_process", "double"),
        3: FieldSpec("cpu_system", "double"),
        4: FieldSpec("tps", "double"),
        5: FieldSpec("mspt_median", "double"),
        6: FieldSpec("mspt_max", "double"),
        7: FieldSpec("players", "int32"),
        8: FieldSpec("entities", "int32"),
        9: FieldSpec("tile_entities", "int32"),
        10: FieldSpec("chunks", "int32"),
        11: FieldSpec("start_time", "int64"),
        12: FieldSpec("end_time", "int64"),
        13: FieldSpec("duration", "int32"),
    },

    "Metrics": {
        1: FieldSpec("tps", "message"),
        2: FieldSpec("tick_duration", "message"),
        3: FieldSpec("cpu_usage_process", "message"),
        4: FieldSpec("cpu_usage_system", "message"),
        5: FieldSpec("memory_usage_heap", "message"),
        6: FieldSpec("memory_usage_non_heap", "message"),
        7: FieldSpec("memory_allocation", "message"),
        8: FieldSpec("world_info", "message"),
        9: FieldSpec("player_ping", "message"),
    },

    "DoubleMetricSeries": {
        1: FieldSpec("start_timestamp_ms", "int64"),
        2: FieldSpec("timestamp_deltas_ms", "uint32", True),
        3: FieldSpec("values", "double", True),
    },

    "AveragesMetricSeries": {
        1: FieldSpec("start_timestamp_ms", "int64"),
        2: FieldSpec("timestamp_deltas_ms", "uint32", True),
        3: FieldSpec("values", "message", True),
    },

    "MemoryUsageMetricSeries": {
        1: FieldSpec("start_timestamp_ms", "int64"),
        2: FieldSpec("timestamp_deltas_ms", "uint32", True),
        3: FieldSpec("values", "message", True),
    },

    "WorldInfoMetricSeries": {
        1: FieldSpec("start_timestamp_ms", "int64"),
        2: FieldSpec("timestamp_deltas_ms", "uint32", True),
        3: FieldSpec("values", "message", True),
    },

    "RollingAverageValues": {
        1: FieldSpec("mean", "double"),
        2: FieldSpec("max", "double"),
        3: FieldSpec("min", "double"),
        4: FieldSpec("median", "double"),
        5: FieldSpec("percentile95", "double"),
    },

    "MemoryUsage": {
        1: FieldSpec("used", "int64"),
        2: FieldSpec("committed", "int64"),
        3: FieldSpec("init", "int64"),
        4: FieldSpec("max", "int64"),
    },

    "WorldInfoValues": {
        1: FieldSpec("players", "int32"),
        2: FieldSpec("entities", "int32"),
        3: FieldSpec("tile_entities", "int32"),
        4: FieldSpec("chunks", "int32"),
    },
}


MESSAGE_FIELDS = {
    ("SamplerData", "metadata"): "SamplerMetadata",
    ("SamplerData", "threads"): "ThreadNode",
    ("SamplerData", "time_window_statistics"): "WindowStatistics",

    ("ThreadNode", "children"): "StackTraceNode",

    ("SamplerMetadata", "thread_dumper"): "ThreadDumper",
    ("SamplerMetadata", "data_aggregator"): "DataAggregator",
    ("SamplerMetadata", "metrics"): "Metrics",

    ("Metrics", "tps"): "DoubleMetricSeries",
    ("Metrics", "tick_duration"): "AveragesMetricSeries",
    ("Metrics", "cpu_usage_process"): "DoubleMetricSeries",
    ("Metrics", "cpu_usage_system"): "DoubleMetricSeries",
    ("Metrics", "memory_usage_heap"): "MemoryUsageMetricSeries",
    ("Metrics", "memory_usage_non_heap"): "MemoryUsageMetricSeries",
    ("Metrics", "memory_allocation"): "DoubleMetricSeries",
    ("Metrics", "world_info"): "WorldInfoMetricSeries",
    ("Metrics", "player_ping"): "AveragesMetricSeries",

    ("AveragesMetricSeries", "values"): "RollingAverageValues",
    ("MemoryUsageMetricSeries", "values"): "MemoryUsage",
    ("WorldInfoMetricSeries", "values"): "WorldInfoValues",
}


ENUMS = {
    ("SamplerMetadata", "sampler_mode"): {
        0: "EXECUTION",
        1: "ALLOCATION",
        2: "LOCK",
    },

    ("SamplerMetadata", "sampler_engine"): {
        0: "JAVA",
        1: "ASYNC",
    },

    ("ThreadDumper", "type"): {
        0: "ALL",
        1: "SPECIFIC",
        2: "REGEX",
    },

    ("DataAggregator", "type"): {
        0: "SIMPLE",
        1: "TICKED",
    },

    ("DataAggregator", "thread_grouper"): {
        0: "BY_NAME",
        1: "BY_POOL",
        2: "AS_ONE",
    },
}
