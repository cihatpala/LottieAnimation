package com.cihat.egitim.lottieanimation.domain.model

/** Pure helpers over the flat category list. */
object CategoryTree {

    fun build(categories: List<Category>): List<CategoryNode> {
        val ids = categories.mapTo(HashSet()) { it.id }
        // A category whose parent is missing is shown at the top instead of disappearing.
        val byParent = categories
            .sortedWith(compareBy({ it.position }, { it.name }))
            .groupBy { c -> c.parentId?.takeIf { it in ids } }
        val visited = HashSet<String>()
        fun nodes(parent: String?): List<CategoryNode> =
            byParent[parent].orEmpty().filter { visited.add(it.id) }.map { CategoryNode(it, nodes(it.id)) }

        val roots = nodes(null).toMutableList()
        // Two devices can move categories into each other; break such a cycle at its first member.
        categories.forEach { c ->
            if (visited.add(c.id)) roots += CategoryNode(c, nodes(c.id))
        }
        return roots
    }

    /** The id itself and every category below it. */
    fun subtreeIds(categories: List<Category>, rootId: String): Set<String> {
        val byParent = categories.groupBy { it.parentId }
        val result = LinkedHashSet<String>()
        val queue = ArrayDeque(listOf(rootId))
        while (queue.isNotEmpty()) {
            val id = queue.removeFirst()
            if (result.add(id)) byParent[id].orEmpty().forEach { queue += it.id }
        }
        return result
    }

    /** Names from the top level category down to [id]. */
    fun path(categories: List<Category>, id: String?): List<String> {
        val byId = categories.associateBy { it.id }
        val names = ArrayDeque<String>()
        val seen = HashSet<String>()
        var current = id?.let { byId[it] }
        while (current != null && seen.add(current.id)) {
            names.addFirst(current.name)
            current = current.parentId?.let { byId[it] }
        }
        return names
    }

    /** Depth first list with the depth of each node, for pickers. */
    fun flatten(nodes: List<CategoryNode>, depth: Int = 0): List<Pair<CategoryNode, Int>> =
        nodes.flatMap { listOf(it to depth) + flatten(it.children, depth + 1) }
}
