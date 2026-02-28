package com.example.watchardemo.adapters

import android.graphics.Color
import android.net.Uri
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.watchardemo.R
import com.example.watchardemo.models.Product
import com.example.watchardemo.models.ProductStatus

class ProductAdapter(
    private val onTryARClick: (Product) -> Unit,
    private val onDeleteClick: (Product) -> Unit
) : ListAdapter<Product, ProductAdapter.ProductViewHolder>(ProductDiffCallback()) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ProductViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_product, parent, false)
        return ProductViewHolder(view)
    }

    override fun onBindViewHolder(holder: ProductViewHolder, position: Int) {
        val product = getItem(position)
        holder.bind(product)
    }

    inner class ProductViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val ivProductImage: ImageView = itemView.findViewById(R.id.ivProductImage)
        private val tvProductName: TextView = itemView.findViewById(R.id.tvProductName)
        private val tvProductCategory: TextView = itemView.findViewById(R.id.tvProductCategory)
        private val tvProductStatus: TextView = itemView.findViewById(R.id.tvProductStatus)
        private val btnTryAR: ImageButton = itemView.findViewById(R.id.btnTryAR)
        private val btnDelete: ImageButton = itemView.findViewById(R.id.btnDelete)

        fun bind(product: Product) {
            // Set product name
            tvProductName.text = product.name

            // Set category
            tvProductCategory.text = product.category.name.lowercase().capitalize()

            // Set product image
            try {
                ivProductImage.setImageURI(Uri.parse(product.imageUri))
            } catch (e: Exception) {
                // Fallback to placeholder if image loading fails
                ivProductImage.setImageResource(R.drawable.ic_launcher_foreground)
            }

            // Set status with appropriate styling
            when (product.status) {
                ProductStatus.READY -> {
                    tvProductStatus.text = "✅ Ready"
                    tvProductStatus.setBackgroundColor(Color.parseColor("#E8F5E9"))
                    tvProductStatus.setTextColor(Color.parseColor("#4CAF50"))
                    btnTryAR.isEnabled = true
                    btnTryAR.alpha = 1.0f
                }
                ProductStatus.PROCESSING -> {
                    tvProductStatus.text = "⚙️ Processing"
                    tvProductStatus.setBackgroundColor(Color.parseColor("#FFF3E0"))
                    tvProductStatus.setTextColor(Color.parseColor("#F57C00"))
                    btnTryAR.isEnabled = false
                    btnTryAR.alpha = 0.5f
                }
                ProductStatus.DOWNLOADING -> {
                    tvProductStatus.text = "📥 Downloading"
                    tvProductStatus.setBackgroundColor(Color.parseColor("#E3F2FD"))
                    tvProductStatus.setTextColor(Color.parseColor("#1976D2"))
                    btnTryAR.isEnabled = false
                    btnTryAR.alpha = 0.5f
                }
                ProductStatus.UPLOADING -> {
                    tvProductStatus.text = "⏫ Uploading"
                    tvProductStatus.setBackgroundColor(Color.parseColor("#E3F2FD"))
                    tvProductStatus.setTextColor(Color.parseColor("#1976D2"))
                    btnTryAR.isEnabled = false
                    btnTryAR.alpha = 0.5f
                }
                ProductStatus.FAILED -> {
                    tvProductStatus.text = "❌ Failed"
                    tvProductStatus.setBackgroundColor(Color.parseColor("#FFEBEE"))
                    tvProductStatus.setTextColor(Color.parseColor("#F44336"))
                    btnTryAR.isEnabled = false
                    btnTryAR.alpha = 0.5f
                }
            }

            // Set click listeners
            btnTryAR.setOnClickListener {
                onTryARClick(product)
            }

            btnDelete.setOnClickListener {
                onDeleteClick(product)
            }

            // Optional: Click on whole item to try AR
            itemView.setOnClickListener {
                if (product.status == ProductStatus.READY) {
                    onTryARClick(product)
                }
            }
        }
    }
}

// DiffUtil for efficient RecyclerView updates
class ProductDiffCallback : DiffUtil.ItemCallback<Product>() {
    override fun areItemsTheSame(oldItem: Product, newItem: Product): Boolean {
        return oldItem.id == newItem.id
    }

    override fun areContentsTheSame(oldItem: Product, newItem: Product): Boolean {
        return oldItem == newItem
    }
}