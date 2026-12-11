# SP-SRC Analysis Report

**Source:** server1.sparkprofile
**Duration:** 1752.101 seconds
**Ticks:** 34242
**Metric series analysed:** 26

## Calculated metric statistics

| Metric | Unit | Samples | Min | Mean | Median | P95 | P99 | Max |
|---|---:|---:|---:|---:|---:|---:|---:|---:|
| Tps | ticks/s | 165 | 6.5612 | 19.7611 | 19.9959 | 20.0217 | 20.0293 | 20.0499 |
| Tick Duration — mean | ms | 175 | 0.1721 | 8.0801 | 7.1290 | 22.9593 | 54.7510 | 126.0110 |
| Tick Duration — max | ms | 175 | 0.9073 | 143.4122 | 22.8143 | 179.7747 | 3798.5916 | 3798.5916 |
| Tick Duration — min | ms | 175 | 0.0137 | 2.5070 | 3.0767 | 6.7447 | 7.5692 | 10.5973 |
| Tick Duration — median | ms | 175 | 0.1448 | 5.8136 | 6.5629 | 15.8612 | 22.3293 | 31.8901 |
| Tick Duration — percentile95 | ms | 175 | 0.3598 | 18.9147 | 10.8877 | 41.4364 | 241.0950 | 679.2412 |
| Cpu Usage Process | percent | 167 | 0.1946 | 9.8157 | 5.3276 | 41.6645 | 62.6026 | 67.6695 |
| Cpu Usage System | percent | 167 | 1.5340 | 57.4548 | 52.9001 | 99.8053 | 100.0000 | 100.0000 |
| Memory Usage Heap — used | MiB | 176 | 272.6310 | 629.3437 | 573.9737 | 1125.8672 | 1242.6962 | 1252.2316 |
| Memory Usage Heap — committed | MiB | 176 | 478.0000 | 894.4830 | 839.0000 | 1470.0000 | 1470.0000 | 1470.0000 |
| Memory Usage Heap — init | MiB | 176 | 124.0000 | 124.0000 | 124.0000 | 124.0000 | 124.0000 | 124.0000 |
| Memory Usage Heap — max | MiB | 176 | 1966.0000 | 1966.0000 | 1966.0000 | 1966.0000 | 1966.0000 | 1966.0000 |
| Memory Usage Non Heap — used | MiB | 176 | 189.1107 | 229.5093 | 247.6887 | 264.6349 | 268.6086 | 268.7723 |
| Memory Usage Non Heap — committed | MiB | 176 | 196.2500 | 237.5810 | 251.8438 | 268.9375 | 271.5156 | 271.6875 |
| Memory Usage Non Heap — init | MiB | 176 | 7.3125 | 7.3125 | 7.3125 | 7.3125 | 7.3125 | 7.3125 |
| Memory Usage Non Heap — max | MiB | 176 | -0.0000 | -0.0000 | -0.0000 | -0.0000 | -0.0000 | -0.0000 |
| Memory Allocation | MiB/s | 175 | 0.6632 | 30.1398 | 24.8329 | 99.0381 | 140.9210 | 148.3020 |
| World Info — entities | count | 96 | 1.0000 | 157.8854 | 163.5000 | 218.0000 | 220.1500 | 242.0000 |
| World Info — chunks | count | 96 | 1.0000 | 629.4375 | 625.0000 | 777.0000 | 911.9500 | 930.0000 |
| World Info — players | count | 95 | 1.0000 | 1.0000 | 1.0000 | 1.0000 | 1.0000 | 1.0000 |
| World Info — tile_entities | count | 94 | 14.0000 | 691.0106 | 524.0000 | 1238.9000 | 1373.8000 | 1411.0000 |
| Player Ping — mean | ms | 67 | 1.0000 | 85.3134 | 1.0000 | 56.8000 | 2144.3600 | 2972.0000 |
| Player Ping — max | ms | 67 | 1.0000 | 85.3134 | 1.0000 | 56.8000 | 2144.3600 | 2972.0000 |
| Player Ping — min | ms | 67 | 1.0000 | 85.3134 | 1.0000 | 56.8000 | 2144.3600 | 2972.0000 |
| Player Ping — median | ms | 67 | 1.0000 | 85.3134 | 1.0000 | 56.8000 | 2144.3600 | 2972.0000 |
| Player Ping — percentile95 | ms | 67 | 1.0000 | 85.3134 | 1.0000 | 56.8000 | 2144.3600 | 2972.0000 |

## Thread and call-tree analysis

- Threads: 1
- Stack nodes analysed: 47185
- Maximum call depth: 138
- Total thread inclusive time: 1740.108 ms

### Top methods by self time

| Method | Source | Self time | Inclusive time |
|---|---|---:|---:|
| `jdk.internal.misc.Unsafe.park` | Unattributed | 1260.0600 ms | 1260.0600 ms |
| `net.minecraft.server.level.ServerChunkCache.getChunk` | Unattributed | 29.9080 ms | 36.6440 ms |
| `net.minecraft.server.MinecraftServer.runServer` | Unattributed | 19.7400 ms | 1740.1080 ms |
| `jdk.internal.misc.Unsafe.unpark` | Unattributed | 19.5600 ms | 19.5600 ms |
| `net.minecraft.world.level.biome.BiomeManager.getBiome` | Unattributed | 14.8800 ms | 47.7040 ms |
| `java.util.HashMap.getNode` | Unattributed | 12.7600 ms | 13.3720 ms |
| `sun.nio.ch.IOUtil.write1` | Unattributed | 12.6080 ms | 12.6080 ms |
| `java.util.Collections$UnmodifiableCollection$1.hasNext` | Unattributed | 9.6680 ms | 10.7120 ms |
| `net.minecraft.server.MinecraftServer.runAllTasksAtTickStart` | Unattributed | 8.9880 ms | 35.5440 ms |
| `java.util.Collections$UnmodifiableCollection$1.<init>` | Unattributed | 8.8760 ms | 9.3760 ms |
| `jdk.internal.misc.Unsafe.allocateInstance` | Unattributed | 8.6120 ms | 8.6120 ms |
| `io.papermc.paper.plugin.manager.PaperEventManager.callEvent` | Unattributed | 6.8720 ms | 8.4280 ms |
| `net.minecraft.world.level.storage.SavedDataStorage.computeIfAbsent` | Unattributed | 6.6960 ms | 6.9000 ms |
| `net.minecraft.server.level.ServerLevel$$Lambda/0x00000000404ae000.test` | Unattributed | 6.6840 ms | 6.8840 ms |
| `net.minecraft.world.level.NaturalSpawner.createState` | Unattributed | 6.6280 ms | 57.9680 ms |

### Class-source self-time totals

| Source | Self time | Share of all method self time |
|---|---:|---:|
| SiddysSimplePlugin | 9.6200 ms | 0.55% |

## Calculation notes

- Statistics are calculated from numeric samples present in the profile.
- Percentiles use linear interpolation over sorted samples.
- CPU fractions are converted to percent; memory and allocation bytes are converted to MiB.
- Missing metrics are omitted rather than estimated.
- Spark's own metadata summary is retained separately from SP-SRC calculations.

Raw profile structures are preserved in `raw_profile.json`.
