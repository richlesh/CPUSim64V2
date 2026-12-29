// SPDX-License-Identifier: Apache-2.0
/*
 * Copyright 2001-2026 Richard Lesh
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package cloud.lesh.CPUSim64;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

public class HashMapLibTest extends BaseTest {
	@Test
	void testStringKeys() {
		String src = """
			START:
			#include <adt/hashmap.asm>
			#call	newHashMap(2, TRUE)
			move	r28, r0
			#call	hashMapPut(r28, "bob", 30)
			#call	hashMapPut(r28, "al", 25)
			#call	hashMapPut(r28, "cy", 41)
			#call	hashMapPut(r28, "al", 26)
			#call	hashMapGet(r28, "al")
			move	r27, r0
			move	r26, r1
			#call	hashMapGet(r28, "zed")
			move	r25, r1
			#call	hashMapSize(r28)
			move	r24, r0
			#call	hashMapRemove(r28, "bob")
			move	r23, r0
			#call	hashMapContains(r28, "bob")
			move	r22, r0
			#call	hashMapContains(r28, "cy")
			move	r21, r0
			#call	hashMapSlot(r28, "dee")
			store	7, r0[0]
			#call	hashMapGet(r28, "dee")
			move	r20, r0
			#call	hashMapKeys(r28)
			#call	vectorSize(r0)
			move	r19, r0
			STOP
			STOP
			FINIS:
			""";
		var tuple = runProgram(src, new String[] {"--DEBUG"});
		var diff = tuple.getRight();
		diff.assertDiff(27, 26);
		diff.assertDiff(26, -1);
		diff.assertDiff(24, 3);
		diff.assertDiff(23, -1);
		diff.assertDiff(21, -1);
		diff.assertDiff(20, 7);
		diff.assertDiff(19, 3);
		assertEquals(0, diff.getReg(25));		// "zed" was not found
		assertEquals(0, diff.getReg(22));		// "bob" was removed
	}

	@Test
	void testIntegerKeysGrow() {
		String src = """
			START:
			#include <adt/hashmap.asm>
			#var	m, i, sq
			#call	newHashMap(1, FALSE)
			move	m, r0
			#for	0, i < 60, 1
				mult	sq, i, i
				#call	hashMapPut(m, i, sq)
			#end_for
			#for	0, i < 60, 2
				#call	hashMapRemove(m, i)
			#end_for
			#call	hashMapSize(m)
			move	r20, r0
			#call	hashMapGet(m, 59)
			move	r19, r0
			#call	hashMapGet(m, 58)
			move	r18, r1
			#call	hashMapClear(m)
			#call	hashMapIsEmpty(m)
			move	r17, r0
			STOP
			STOP
			FINIS:
			""";
		var tuple = runProgram(src, new String[] {"--DEBUG"});
		var diff = tuple.getRight();
		diff.assertDiff(20, 30);
		diff.assertDiff(19, 3481);
		diff.assertDiff(17, -1);
		assertEquals(0, diff.getReg(18));		// 58 was removed
	}
}
