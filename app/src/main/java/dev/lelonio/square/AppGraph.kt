package dev.lelonio.square

import dev.lelonio.square.data.repository.HomeRepository
import dev.lelonio.square.data.repository.LibraryRepository

/**
 * The parts of the new foundation, made once for the process.
 *
 * Hand-written, like [SquareApplication] beside it, and for the same reason:
 * small enough not to need a DI library. It grows as the rebuild moves pieces
 * onto it (the home repository, the service session, the playback connection),
 * and [SquareApplication]'s own fields move here as their callers do.
 */
class AppGraph(app: SquareApplication) {

    /** The listener's library on either service, kept between starts. */
    val library: LibraryRepository = LibraryRepository(app.filesDir)

    /** YouTube Music's home page, its first page kept between starts. */
    val home: HomeRepository = HomeRepository(app.filesDir)
}
