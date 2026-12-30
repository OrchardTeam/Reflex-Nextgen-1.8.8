/*
 * Copyright © 2026 Reflex Team. Licensed under the MIT License.
 * See the LICENSE file in the project root for details.
 */

package reflex.client.feature.module.impl.culling;

public class CullState {
    public int misses = 0;

    public double next = 0;
    public double asked = -1000;
}
