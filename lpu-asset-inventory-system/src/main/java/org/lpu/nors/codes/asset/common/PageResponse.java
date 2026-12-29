package org.lpu.nors.codes.asset.common;

import java.util.List;

public record PageResponse<T>(List<T> records, long total, int offset, int limit) {
}
