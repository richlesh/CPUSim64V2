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

#ifndef _HASHMAP_ASM
#define _HASHMAP_ASM
#export *		// all labels are visible to other modules (assemble -r)
#include <system/io.asm>
#include <system/string.def>
#include <system/system.asm>
#include <adt/vector.asm>

	jump	HASHMAP_ASM_END

///////////////////////////////////////////////////////////////////////////////
// HashMap
// Maps keys to values.  The keys are either all strings (compared by their
// contents) or all integers; values are any word (integer, float bits or an
// address).  Uses open addressing with linear probing and grows when it is
// three quarters full.  Is not thread safe.
// A hash map is a heap allocated block with the following structure:
// 0:	int		number of slots
// 1:	int		number of entries
// 2:	int		number of slots in use (entries and removed entries)
// 3:	addr	keys, one per slot
// 4:	addr	values, one per slot
// 5:	addr	slot states: 0 empty, 1 entry, 2 removed entry
// 6:	bool	TRUE if the keys are strings
///////////////////////////////////////////////////////////////////////////////

#define	_HASHMAP_CAPACITY		0
#define	_HASHMAP_COUNT			1
#define	_HASHMAP_USED			2
#define	_HASHMAP_KEYS			3
#define	_HASHMAP_VALUES			4
#define	_HASHMAP_STATES			5
#define	_HASHMAP_STRING_KEYS	6
#define	_HASHMAP_END			7

#define	_HASHMAP_EMPTY			0
#define	_HASHMAP_FULL			1
#define	_HASHMAP_REMOVED		2

///////////////////////////////////////////////////////////////////////////////
// newHashMap(capacity, stringKeys)
// Creates a new hash map and returns its address.
// capacity		number of entries to make room for.
// stringKeys	TRUE if the keys are strings, FALSE if they are integers.
///////////////////////////////////////////////////////////////////////////////
#def_func newHashMap(capacity, stringKeys)
	#var	map, cap, keys
	load	cap, capacity
	add		cap, cap			// twice the entries, so it starts at most half full
	#if_cond	cap < 8
		move	cap, 8
	#end_cond
	#call	alloc(_HASHMAP_END)
	move	map, r0
	store	cap, map[_HASHMAP_CAPACITY]
	store	0, map[_HASHMAP_COUNT]
	store	0, map[_HASHMAP_USED]
	load	keys, stringKeys
	store	keys, map[_HASHMAP_STRING_KEYS]
	#call	_hashMapAllocSlots(map, cap)
	#return	map
#end_func

///////////////////////////////////////////////////////////////////////////////
// _hashMapAllocSlots(map, capacity)
// Allocates empty key, value and state arrays of capacity slots.
///////////////////////////////////////////////////////////////////////////////
#def_func _hashMapAllocSlots(mapArg, capacity)
	#var	map, cap, arr
	load	map, mapArg
	load	cap, capacity
	#call	alloc(cap)
	#call	_hashMapCheckAlloc(r0, cap)
	store	r0, map[_HASHMAP_KEYS]
	#call	alloc(cap)
	#call	_hashMapCheckAlloc(r0, cap)
	store	r0, map[_HASHMAP_VALUES]
	#call	alloc(cap)
	#call	_hashMapCheckAlloc(r0, cap)
	move	arr, r0
	#call	memclear(arr, cap)
	store	arr, map[_HASHMAP_STATES]
	store	cap, map[_HASHMAP_CAPACITY]
#end_func

///////////////////////////////////////////////////////////////////////////////
// _hashMapCheckAlloc(addr, size)
// Stops the program if an allocation of size words failed (addr is 0).
// Returns addr.
///////////////////////////////////////////////////////////////////////////////
#def_func _hashMapCheckAlloc(addrArg, sizeArg)
	#var	addr, size
	load	addr, addrArg
	#if_cond	addr == 0
		load	size, sizeArg
		#call	fatal("Can't allocate a hash map of %d slots!\n", size)
	#end_cond
	#return	addr
#end_func

///////////////////////////////////////////////////////////////////////////////
// _hashMapFind(map, key)
// Returns in r0 the slot that holds key, or, if the key is not in the map, the
// slot where it should be added.  r1 is TRUE if the key was found.
///////////////////////////////////////////////////////////////////////////////
#def_func _hashMapFind(mapArg, keyArg)
	#var	map, key, cap, keys, states, i, state, avail, k, strKeys, found
	load	map, mapArg
	load	key, keyArg
	load	cap, map[_HASHMAP_CAPACITY]
	load	keys, map[_HASHMAP_KEYS]
	load	states, map[_HASHMAP_STATES]
	load	strKeys, map[_HASHMAP_STRING_KEYS]
	#if_cond	strKeys
		#macro	HASH_CODE(key)
	#else_cond
		move	r0, key
	#end_cond
	div		r2, i, r0, cap		// i = hash % capacity
	#if_cond	i < 0
		add		i, cap
	#end_cond
	move	avail, -1
	move	found, FALSE
	#while	TRUE
		load	state, states[i]
		#if_cond	state == _HASHMAP_EMPTY
			#if_cond	avail < 0
				move	avail, i
			#end_cond
			#break
		#end_cond
		#if_cond	state == _HASHMAP_FULL
			load	k, keys[i]
			#if_cond	strKeys
				#macro	STRCMP(k, key)
			#else_cond
				sub		r0, k, key
			#end_cond
			#if_cond	r0 == 0
				move	avail, i
				move	found, TRUE
				#break
			#end_cond
		#else_cond
			#if_cond	avail < 0		// a removed entry: the key can go here
				move	avail, i
			#end_cond
		#end_cond
		add		i, 1
		#if_cond	i == cap
			move	i, 0
		#end_cond
	#end_while
	move	r1, found
	#return	avail
#end_func

///////////////////////////////////////////////////////////////////////////////
// _hashMapGrow(map)
// Doubles the number of slots and puts the entries back in.
///////////////////////////////////////////////////////////////////////////////
#def_func _hashMapGrow(mapArg)
	#var	map, cap, keys, values, states, i, state, newCap
	load	map, mapArg
	load	cap, map[_HASHMAP_CAPACITY]
	load	keys, map[_HASHMAP_KEYS]
	load	values, map[_HASHMAP_VALUES]
	load	states, map[_HASHMAP_STATES]
	add		newCap, cap, cap
	#call	_hashMapAllocSlots(map, newCap)
	store	0, map[_HASHMAP_COUNT]
	store	0, map[_HASHMAP_USED]
	#for	0, i < cap, 1
		load	state, states[i]
		#if_cond	state == _HASHMAP_FULL
			load	r2, keys[i]
			load	r3, values[i]
			#call	hashMapPut(map, r2, r3)
		#end_cond
	#end_for
	#call	free(keys)
	#call	free(values)
	#call	free(states)
#end_func

///////////////////////////////////////////////////////////////////////////////
// hashMapSlot(map, key)
// Returns the address of the value of key, adding the key with the value 0
// if it is not in the map.
///////////////////////////////////////////////////////////////////////////////
#def_func hashMapSlot(mapArg, keyArg)
	#var	map, key, i, used, cap, states, state, arr, count
	load	map, mapArg
	load	key, keyArg
	load	used, map[_HASHMAP_USED]
	load	cap, map[_HASHMAP_CAPACITY]
	add		used, 1
	mult	used, 4
	mult	cap, 3
	#if_cond	used > cap			// keep it at most three quarters full
		#call	_hashMapGrow(map)
	#end_cond
	#call	_hashMapFind(map, key)
	move	i, r0
	#if_cond	r1 == FALSE
		load	states, map[_HASHMAP_STATES]
		load	state, states[i]
		#if_cond	state == _HASHMAP_EMPTY
			load	used, map[_HASHMAP_USED]
			add		used, 1
			store	used, map[_HASHMAP_USED]
		#end_cond
		store	_HASHMAP_FULL, states[i]
		load	arr, map[_HASHMAP_KEYS]
		store	key, arr[i]
		load	arr, map[_HASHMAP_VALUES]
		store	0, arr[i]
		load	count, map[_HASHMAP_COUNT]
		add		count, 1
		store	count, map[_HASHMAP_COUNT]
	#end_cond
	load	arr, map[_HASHMAP_VALUES]
	add		arr, i
	#return	arr
#end_func

///////////////////////////////////////////////////////////////////////////////
// hashMapPut(map, key, value)
// Sets the value of key, adding the key if it is not in the map.
///////////////////////////////////////////////////////////////////////////////
#def_func hashMapPut(mapArg, keyArg, valueArg)
	#var	map, key, value
	load	map, mapArg
	load	key, keyArg
	load	value, valueArg
	#call	hashMapSlot(map, key)
	store	value, r0[0]
#end_func

///////////////////////////////////////////////////////////////////////////////
// hashMapGet(map, key)
// Returns the value of key in r0, or 0 if the key is not in the map.
// r1 is TRUE if the key was found, FALSE if not.
///////////////////////////////////////////////////////////////////////////////
#def_func hashMapGet(mapArg, keyArg)
	#var	map, key, value, found, arr
	load	map, mapArg
	load	key, keyArg
	move	value, 0
	#call	_hashMapFind(map, key)
	move	found, r1
	#if_cond	found
		load	arr, map[_HASHMAP_VALUES]
		add		arr, r0
		load	value, arr[0]
	#end_cond
	move	r1, found
	#return	value
#end_func

///////////////////////////////////////////////////////////////////////////////
// hashMapContains(map, key)
// Returns TRUE if key is in the map, FALSE if not.
///////////////////////////////////////////////////////////////////////////////
#def_func hashMapContains(mapArg, keyArg)
	#var	map, key
	load	map, mapArg
	load	key, keyArg
	#call	_hashMapFind(map, key)
	#return	r1
#end_func

///////////////////////////////////////////////////////////////////////////////
// hashMapRemove(map, key)
// Removes key from the map.  Returns TRUE if it was in the map, FALSE if not.
///////////////////////////////////////////////////////////////////////////////
#def_func hashMapRemove(mapArg, keyArg)
	#var	map, key, found, states, count
	load	map, mapArg
	load	key, keyArg
	#call	_hashMapFind(map, key)
	move	found, r1
	#if_cond	found
		load	states, map[_HASHMAP_STATES]
		add		states, r0
		store	_HASHMAP_REMOVED, states[0]
		load	count, map[_HASHMAP_COUNT]
		sub		count, 1
		store	count, map[_HASHMAP_COUNT]
	#end_cond
	#return	found
#end_func

///////////////////////////////////////////////////////////////////////////////
// hashMapSize(map)
// Returns the number of entries in the map.
///////////////////////////////////////////////////////////////////////////////
#def_func hashMapSize(mapArg)
	#var	map
	load	map, mapArg
	load	r0, map[_HASHMAP_COUNT]
#end_func

///////////////////////////////////////////////////////////////////////////////
// hashMapIsEmpty(map)
// Returns TRUE if the map has no entries.
///////////////////////////////////////////////////////////////////////////////
#def_func hashMapIsEmpty(mapArg)
	#var	map, count
	load	map, mapArg
	load	count, map[_HASHMAP_COUNT]
	#macro	TO_NOT_BOOLEAN(count)
#end_func

///////////////////////////////////////////////////////////////////////////////
// hashMapClear(map)
// Removes all the entries.
///////////////////////////////////////////////////////////////////////////////
#def_func hashMapClear(mapArg)
	#var	map, states, cap
	load	map, mapArg
	load	states, map[_HASHMAP_STATES]
	load	cap, map[_HASHMAP_CAPACITY]
	#call	memclear(states, cap)
	store	0, map[_HASHMAP_COUNT]
	store	0, map[_HASHMAP_USED]
#end_func

///////////////////////////////////////////////////////////////////////////////
// hashMapKeys(map)
// Returns a new vector holding the keys of the map.
///////////////////////////////////////////////////////////////////////////////
#def_func hashMapKeys(mapArg)
	#var	map, cap, keys, states, i, state, vec, count
	load	map, mapArg
	load	cap, map[_HASHMAP_CAPACITY]
	load	keys, map[_HASHMAP_KEYS]
	load	states, map[_HASHMAP_STATES]
	load	count, map[_HASHMAP_COUNT]
	#call	newVector(count)
	move	vec, r0
	#for	0, i < cap, 1
		load	state, states[i]
		#if_cond	state == _HASHMAP_FULL
			load	r2, keys[i]
			#call	vectorAdd(vec, r2)
		#end_cond
	#end_for
	#return	vec
#end_func

///////////////////////////////////////////////////////////////////////////////
// hashMapValues(map)
// Returns a new vector holding the values of the map, in the same order as
// the keys returned by hashMapKeys().
///////////////////////////////////////////////////////////////////////////////
#def_func hashMapValues(mapArg)
	#var	map, cap, values, states, i, state, vec, count
	load	map, mapArg
	load	cap, map[_HASHMAP_CAPACITY]
	load	values, map[_HASHMAP_VALUES]
	load	states, map[_HASHMAP_STATES]
	load	count, map[_HASHMAP_COUNT]
	#call	newVector(count)
	move	vec, r0
	#for	0, i < cap, 1
		load	state, states[i]
		#if_cond	state == _HASHMAP_FULL
			load	r2, values[i]
			#call	vectorAdd(vec, r2)
		#end_cond
	#end_for
	#return	vec
#end_func

///////////////////////////////////////////////////////////////////////////////
// hashMapFree(map)
// Deallocates the map.  The keys and values themselves are not freed.
///////////////////////////////////////////////////////////////////////////////
#def_func hashMapFree(mapArg)
	#var	map, arr
	load	map, mapArg
	load	arr, map[_HASHMAP_KEYS]
	#call	free(arr)
	load	arr, map[_HASHMAP_VALUES]
	#call	free(arr)
	load	arr, map[_HASHMAP_STATES]
	#call	free(arr)
	#call	free(map)
#end_func

HASHMAP_ASM_END: nop
#endif
