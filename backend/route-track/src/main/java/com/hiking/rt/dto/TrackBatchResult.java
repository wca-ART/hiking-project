package com.hiking.rt.dto;

import lombok.AllArgsConstructor;
import lombok.Data;

/** accepted = 新入库点数；duplicated = 因幂等键被跳过的点数。 */
@Data
@AllArgsConstructor
public class TrackBatchResult {

    private int accepted;
    private int duplicated;
}